import type { AdminIdentity, AuthSessionResponse } from "../types/api";
import {
  clearSession,
  clearSessionIfCurrent,
  getSessionSnapshot,
  rotateTokensIfCurrent,
  startSession,
  type TokenPair,
} from "./sessionStore";

export type ApiErrorCode = "network" | "unauthorized" | "forbidden" | "server" | "request" | "unknown";

export class ApiError extends Error {
  constructor(readonly code: ApiErrorCode, readonly status?: number) {
    super(code);
    this.name = "ApiError";
  }
}

const configuredBaseUrl = import.meta.env.VITE_API_BASE_URL?.trim();
export const API_BASE_URL = (configuredBaseUrl || "/api/v1").replace(/\/$/, "");

if (import.meta.env.PROD) {
  const productionUrl = configuredBaseUrl ? new URL(configuredBaseUrl, window.location.origin) : null;
  if (window.location.protocol !== "https:" || (productionUrl && productionUrl.protocol !== "https:")) {
    throw new Error("L’application et l’API de production doivent utiliser HTTPS.");
  }
}

interface RefreshFlight {
  generation: number;
  refreshToken: string;
  promise: Promise<"updated" | "expired" | "temporary">;
}

let refreshFlight: RefreshFlight | null = null;

export async function loginAdmin(email: string, password: string): Promise<AdminIdentity> {
  clearSession();
  const response = await rawRequest<AuthSessionResponse>("/auth/login", {
    method: "POST",
    body: JSON.stringify({ email, password }),
  });

  let identity: AdminIdentity;
  try {
    identity = await fetchAdminIdentity(response.accessToken);
  } catch (error) {
    await revokeUnacceptedSession(response.refreshToken);
    throw error;
  }

  if (!identity.roles.includes("ADMIN")) {
    await revokeUnacceptedSession(response.refreshToken);
    throw new ApiError("forbidden", 403);
  }
  startSession(identity, response);
  return identity;
}

export async function logout(): Promise<void> {
  const refreshToken = getSessionSnapshot().tokens?.refreshToken;
  clearSession();
  if (!refreshToken) return;
  try {
    await rawRequest<void>("/auth/logout", {
      method: "POST",
      body: JSON.stringify({ refreshToken }),
    });
  } catch {
    // Local credentials are cleared even when the remote service cannot be reached.
  }
}

export async function apiRequest<T>(path: string, init: RequestInit = {}): Promise<T> {
  const initial = getSessionSnapshot();
  const response = await fetchWithToken(path, init, initial.tokens?.accessToken);

  if (response.status === 401 && initial.tokens && !isAuthEndpoint(path)) {
    const result = await refreshTokens(initial);
    if (result === "updated") {
      const current = getSessionSnapshot();
      if (current.status === "authenticated") {
        const retry = await fetchWithToken(path, init, current.tokens?.accessToken);
        if (retry.status === 403) {
          clearSession();
          throw new ApiError("forbidden", 403);
        }
        return parseResponse<T>(retry);
      }
    }
    if (result === "expired") throw new ApiError("unauthorized", 401);
    if (result === "temporary") throw new ApiError("network");
  }

  if (response.status === 403) {
    clearSession();
    throw new ApiError("forbidden", 403);
  }
  return parseResponse<T>(response);
}

async function refreshTokens(
  initial: ReturnType<typeof getSessionSnapshot>,
): Promise<"updated" | "expired" | "temporary"> {
  const tokenPair = initial.tokens;
  if (!tokenPair || initial.status !== "authenticated") return "expired";
  if (
    refreshFlight?.generation === initial.generation &&
    refreshFlight.refreshToken === tokenPair.refreshToken
  ) return refreshFlight.promise;

  const promise = performRefresh(initial.generation, tokenPair);
  const flight: RefreshFlight = {
    generation: initial.generation,
    refreshToken: tokenPair.refreshToken,
    promise,
  };
  refreshFlight = flight;
  try {
    return await promise;
  } finally {
    if (refreshFlight === flight) refreshFlight = null;
  }
}

async function performRefresh(
  generation: number,
  previous: TokenPair,
): Promise<"updated" | "expired" | "temporary"> {
  try {
    const response = await fetch(`${API_BASE_URL}/auth/refresh`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Accept: "application/json" },
      body: JSON.stringify({ refreshToken: previous.refreshToken }),
    });
    if (response.status === 401 || response.status === 410) {
      clearSessionIfCurrent(generation, previous.refreshToken);
      return "expired";
    }
    if (!response.ok) return "temporary";
    const body = await response.json() as AuthSessionResponse;
    const updated = rotateTokensIfCurrent(generation, previous.refreshToken, {
      accessToken: body.accessToken,
      refreshToken: body.refreshToken,
    });
    return updated ? "updated" : "expired";
  } catch {
    return "temporary";
  }
}

async function fetchAdminIdentity(accessToken: string): Promise<AdminIdentity> {
  const response = await fetch(`${API_BASE_URL}/admin/session`, {
    headers: { Accept: "application/json", Authorization: `Bearer ${accessToken}` },
  });
  if (!response.ok) throw mapResponseError(response.status);
  return await response.json() as AdminIdentity;
}

async function revokeUnacceptedSession(refreshToken: string): Promise<void> {
  try {
    await rawRequest<void>("/auth/logout", {
      method: "POST",
      body: JSON.stringify({ refreshToken }),
    });
  } catch {
    // The rejected session is never kept in browser memory; never log its token.
  }
}

async function fetchWithToken(path: string, init: RequestInit, accessToken?: string): Promise<Response> {
  const headers = new Headers(init.headers);
  headers.set("Accept", "application/json");
  if (init.body && !headers.has("Content-Type")) headers.set("Content-Type", "application/json");
  if (accessToken) headers.set("Authorization", `Bearer ${accessToken}`);
  try {
    return await fetch(`${API_BASE_URL}${path}`, { ...init, headers });
  } catch {
    throw new ApiError("network");
  }
}

async function rawRequest<T>(path: string, init: RequestInit): Promise<T> {
  return parseResponse<T>(await fetchWithToken(path, init));
}

async function parseResponse<T>(response: Response): Promise<T> {
  if (response.status === 204) return undefined as T;
  if (!response.ok) throw mapResponseError(response.status);
  try {
    return await response.json() as T;
  } catch {
    throw new ApiError("unknown", response.status);
  }
}

function mapResponseError(status: number): ApiError {
  if (status === 401) return new ApiError("unauthorized", status);
  if (status === 403) return new ApiError("forbidden", status);
  if (status >= 500) return new ApiError("server", status);
  if (status >= 400) return new ApiError("request", status);
  return new ApiError("unknown", status);
}

function isAuthEndpoint(path: string): boolean {
  return path.startsWith("/auth/");
}

export function resetHttpClientForTests(): void {
  refreshFlight = null;
}
