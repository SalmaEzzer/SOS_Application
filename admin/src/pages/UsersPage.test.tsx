import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { LocaleProvider } from "../app/LocaleProvider";
import { ApiError } from "../services/httpClient";
import { getAdminUser, getAdminUsers } from "../services/adminUsers";
import { UsersPage } from "./UsersPage";

vi.mock("../services/adminUsers", () => ({ getAdminUser: vi.fn(), getAdminUsers: vi.fn() }));

const mockedGetAdminUsers = vi.mocked(getAdminUsers);
const mockedGetAdminUser = vi.mocked(getAdminUser);
const pageInfo = { page: 0, size: 20, totalElements: 1, totalPages: 1, hasNext: false };
const user = {
  id: "u-1",
  email: "personne@example.ma",
  displayName: "Samira",
  status: "ACTIVE" as const,
  preferredLocale: "fr-MA" as const,
  createdAt: "2026-12-01T12:00:00Z",
};

function renderPage() {
  return render(<LocaleProvider><MemoryRouter initialEntries={["/users"]}><Routes><Route path="/users/:userId?" element={<UsersPage />} /></Routes></MemoryRouter></LocaleProvider>);
}

describe("UsersPage", () => {
  beforeEach(() => {
    mockedGetAdminUsers.mockReset();
    mockedGetAdminUser.mockReset();
    mockedGetAdminUsers.mockResolvedValue({ content: [user], page: pageInfo });
    mockedGetAdminUser.mockResolvedValue(user);
  });

  it("charge et affiche les champs de compte prévus par le contrat", async () => {
    renderPage();
    expect(screen.getByRole("status")).toBeInTheDocument();
    expect(await screen.findByText("personne@example.ma")).toBeInTheDocument();
    expect(screen.getByText("Samira")).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Actif" })).toBeInTheDocument();
    expect(screen.getByText("Français")).toBeInTheDocument();
    expect(mockedGetAdminUsers).toHaveBeenCalledWith({ page: 0, size: 20, sort: "createdAt,desc" });
  });

  it("transmet les filtres documentés et revient à la première page", async () => {
    renderPage();
    await screen.findByText("personne@example.ma");
    fireEvent.change(screen.getByRole("combobox", { name: "Statut" }), { target: { value: "SUSPENDED" } });
    await waitFor(() => expect(mockedGetAdminUsers).toHaveBeenLastCalledWith({ page: 0, size: 20, sort: "createdAt,desc", status: "SUSPENDED" }));
    fireEvent.change(screen.getByRole("searchbox", { name: "Rechercher un compte" }), { target: { value: "samira" } });
    fireEvent.click(screen.getByRole("button", { name: "Rechercher" }));
    await waitFor(() => expect(mockedGetAdminUsers).toHaveBeenLastCalledWith({ page: 0, size: 20, sort: "createdAt,desc", status: "SUSPENDED", q: "samira" }));
  });

  it("affiche l’état vide sans inventer de ligne", async () => {
    mockedGetAdminUsers.mockResolvedValue({ content: [], page: { ...pageInfo, totalElements: 0, totalPages: 0 } });
    renderPage();
    expect(await screen.findByText("Aucun utilisateur trouvé")).toBeInTheDocument();
    expect(screen.queryByRole("row", { name: /personne@example.ma/ })).not.toBeInTheDocument();
  });

  it("explique une route indisponible et permet de réessayer", async () => {
    mockedGetAdminUsers.mockRejectedValueOnce(new ApiError("request", 404)).mockResolvedValueOnce({ content: [user], page: pageInfo });
    renderPage();
    expect(await screen.findByText("Le serveur ne propose pas encore cette API (ou cette route). Réessayez plus tard.")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Réessayer" }));
    expect(await screen.findByText("personne@example.ma")).toBeInTheDocument();
  });

  it("affiche un message générique et une action de nouvelle tentative", async () => {
    mockedGetAdminUsers.mockRejectedValue(new ApiError("network"));
    renderPage();
    expect(await screen.findByText("Une erreur est survenue lors de la récupération des comptes. Vérifiez la connexion puis réessayez.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Réessayer" })).toBeInTheDocument();
  });

  it("ouvre le détail depuis le nom et n’affiche que les champs du contrat", async () => {
    renderPage();
    fireEvent.click(await screen.findByRole("link", { name: "Samira" }));
    expect(await screen.findByText("u-1")).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Détail de l’utilisateur" })).toBeInTheDocument();
    expect(screen.getByText("personne@example.ma")).toBeInTheDocument();
    expect(mockedGetAdminUser).toHaveBeenCalledWith("u-1");
  });

  it("gère le chargement, le compte absent et le nouvel essai du détail", async () => {
    mockedGetAdminUser.mockRejectedValueOnce(new ApiError("request", 404)).mockResolvedValueOnce(user);
    render(<LocaleProvider><MemoryRouter initialEntries={["/users/u-1"]}><Routes><Route path="/users/:userId" element={<UsersPage />} /></Routes></MemoryRouter></LocaleProvider>);
    expect(screen.getByRole("status")).toBeInTheDocument();
    expect(await screen.findByRole("heading", { name: "Utilisateur introuvable" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Réessayer" }));
    expect(await screen.findByText("personne@example.ma")).toBeInTheDocument();
  });
});
