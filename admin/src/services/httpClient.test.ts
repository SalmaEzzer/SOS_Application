import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError, apiRequest, loginAdmin, logout, resetHttpClientForTests } from "./httpClient";
import { getSessionSnapshot, resetSessionForTests } from "./sessionStore";

const identity = { userId: "u-1", email: "admin@sos.test", roles: ["ADMIN"] };
const tokens = { accessToken: "access-test", refreshToken: "refresh-test" };
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

describe("admin HTTP session", () => {
  beforeEach(() => { resetSessionForTests(); resetHttpClientForTests(); });
  afterEach(() => vi.restoreAllMocks());

  it("accepts only identities confirmed as ADMIN by the backend", async () => {
    const fetchMock = vi.spyOn(globalThis, "fetch")
      .mockResolvedValueOnce(json(tokens))
      .mockResolvedValueOnce(json({ ...identity, roles: ["USER"] }))
      .mockResolvedValueOnce(new Response(null, { status: 204 }));
    await expect(loginAdmin("user@sos.test", "password")).rejects.toMatchObject({ code: "forbidden" });
    expect(getSessionSnapshot().tokens).toBeNull();
    expect(fetchMock).toHaveBeenCalledTimes(3);
  });

  it("concurrently refreshes once and logout prevents a late refresh from restoring the session", async () => {
    const initial = await loginFixture();
    let finishRefresh!: (response: Response) => void;
    let refreshStarted!: () => void;
    const started = new Promise<void>((resolve) => { refreshStarted = resolve; });
    const refreshResponse = new Promise<Response>((resolve) => { finishRefresh = resolve; });
    const fetchMock = vi.spyOn(globalThis, "fetch").mockImplementation((input) => {
      const url = String(input);
      if (url.endsWith("/auth/refresh")) { refreshStarted(); return refreshResponse; }
      if (url.endsWith("/auth/logout")) return Promise.resolve(new Response(null, { status: 204 }));
      return Promise.resolve(new Response(null, { status: 401 }));
    });
    const first = apiRequest("/resources");
    const second = apiRequest("/resources");
    const settled = Promise.allSettled([first, second]);
    await started;
    await logout();
    finishRefresh(json({ ...initial, accessToken: "late-access", refreshToken: "late-refresh" }));
    const results = await settled;
    expect(results.every((result) => result.status === "rejected" && result.reason instanceof ApiError)).toBe(true);
    expect(getSessionSnapshot().status).toBe("guest");
    expect(fetchMock.mock.calls.filter(([url]) => String(url).endsWith("/auth/refresh"))).toHaveLength(1);
  });

  it("maps network failures without exposing request credentials", async () => {
    vi.spyOn(globalThis, "fetch").mockRejectedValue(new TypeError("offline"));
    await expect(loginAdmin("admin@sos.test", "secret-password")).rejects.toMatchObject({ code: "network" });
    expect(getSessionSnapshot().tokens).toBeNull();
  });
});

async function loginFixture() {
  vi.spyOn(globalThis, "fetch")
    .mockResolvedValueOnce(json(tokens))
    .mockResolvedValueOnce(json(identity));
  await loginAdmin("admin@sos.test", "password");
  vi.restoreAllMocks();
  return tokens;
}
