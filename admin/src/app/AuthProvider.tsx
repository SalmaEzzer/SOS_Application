import { createContext, useContext, useSyncExternalStore, type PropsWithChildren } from "react";
import { clearSession, getSessionView, subscribeSession, type SessionView } from "../services/sessionStore";
import { loginAdmin, logout } from "../services/httpClient";

const AuthContext = createContext<SessionView | null>(null);

export function AuthProvider({ children }: PropsWithChildren) {
  const session = useSyncExternalStore(subscribeSession, getSessionView, getSessionView);
  return <AuthContext.Provider value={session}>{children}</AuthContext.Provider>;
}

export function useAuth(): SessionView {
  const context = useContext(AuthContext);
  if (!context) throw new Error("useAuth doit être utilisé dans AuthProvider.");
  return context;
}

export const authActions = {
  login: loginAdmin,
  logout,
  clear: clearSession,
};
