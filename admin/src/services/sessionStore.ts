import type { AdminIdentity, AuthSessionResponse } from "../types/api";

export type SessionStatus = "guest" | "authenticated" | "expired";
export interface SessionView {
  status: SessionStatus;
  identity: AdminIdentity | null;
}
export interface TokenPair {
  accessToken: string;
  refreshToken: string;
}
interface SessionSnapshot extends SessionView {
  tokens: TokenPair | null;
  generation: number;
}

let snapshot: SessionSnapshot = { status: "guest", identity: null, tokens: null, generation: 0 };
let viewSnapshot: SessionView = { status: "guest", identity: null };
const listeners = new Set<() => void>();

export function subscribeSession(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function getSessionView(): SessionView {
  return viewSnapshot;
}

export function getSessionSnapshot(): Readonly<SessionSnapshot> {
  return snapshot;
}

export function startSession(identity: AdminIdentity, response: AuthSessionResponse): void {
  snapshot = {
    status: "authenticated",
    identity,
    tokens: { accessToken: response.accessToken, refreshToken: response.refreshToken },
    generation: snapshot.generation + 1,
  };
  publish();
}

export function rotateTokensIfCurrent(
  generation: number,
  expectedRefreshToken: string,
  tokens: TokenPair,
): boolean {
  if (
    snapshot.generation !== generation ||
    snapshot.status !== "authenticated" ||
    snapshot.tokens?.refreshToken !== expectedRefreshToken
  ) return false;
  snapshot = { ...snapshot, tokens };
  publish();
  return true;
}

export function clearSession(expired = false): void {
  snapshot = {
    status: expired ? "expired" : "guest",
    identity: null,
    tokens: null,
    generation: snapshot.generation + 1,
  };
  publish();
}

export function clearSessionIfCurrent(generation: number, refreshToken: string, expired = true): boolean {
  if (snapshot.generation !== generation || snapshot.tokens?.refreshToken !== refreshToken) return false;
  clearSession(expired);
  return true;
}

export function resetSessionForTests(): void {
  snapshot = { status: "guest", identity: null, tokens: null, generation: 0 };
  publish();
}

function publish(): void {
  viewSnapshot = { status: snapshot.status, identity: snapshot.identity };
  listeners.forEach((listener) => listener());
}
