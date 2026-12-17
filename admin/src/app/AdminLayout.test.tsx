import { fireEvent, render, screen } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { AdminLayout } from "./AdminLayout";
import { AuthProvider } from "./AuthProvider";
import { LocaleProvider } from "./LocaleProvider";
import { startSession, resetSessionForTests } from "../services/sessionStore";

describe("AdminLayout", () => {
  beforeEach(() => {
    resetSessionForTests();
    startSession({ userId: "admin-1", email: "admin@sos.test", roles: ["ADMIN"] }, {
      user: { id: "admin-1", email: "admin@sos.test", displayName: null, preferredLocale: "fr-MA", status: "ACTIVE" },
      accessToken: "only-in-memory", accessTokenExpiresIn: 900, refreshToken: "only-in-memory-refresh", refreshTokenExpiresIn: 604800,
    });
  });
  afterEach(() => resetSessionForTests());

  it("navigates between admin pages and switches layout direction to Arabic RTL", () => {
    render(<AuthProvider><LocaleProvider><MemoryRouter initialEntries={["/dashboard"]}><Routes>
      <Route element={<AdminLayout />}><Route path="/dashboard" element={<h1>Accueil admin</h1>} /><Route path="/resources" element={<h1>Page ressources</h1>} /></Route>
    </Routes></MemoryRouter></LocaleProvider></AuthProvider>);

    expect(screen.getByRole("heading", { name: "Accueil admin" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("link", { name: /Ressources/ }));
    expect(screen.getByRole("heading", { name: "Page ressources" })).toBeInTheDocument();
    fireEvent.change(screen.getByRole("combobox", { name: "Langue de l’interface" }), { target: { value: "ar-MA" } });
    expect(document.querySelector(".app-shell")).toHaveAttribute("dir", "rtl");
    expect(screen.getByRole("link", { name: /الموارد/ })).toBeInTheDocument();
  });
});
