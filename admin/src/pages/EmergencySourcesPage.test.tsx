import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { LocaleProvider } from "../app/LocaleProvider";
import { ApiError } from "../services/httpClient";
import {
  createAdminEmergencySource,
  getAdminEmergencySources,
  updateAdminEmergencySource,
} from "../services/adminEmergencySources";
import { EmergencySourcesPage } from "./EmergencySourcesPage";

vi.mock("../services/adminEmergencySources", () => ({
  createAdminEmergencySource: vi.fn(),
  getAdminEmergencySources: vi.fn(),
  updateAdminEmergencySource: vi.fn(),
}));

const mockedCreate = vi.mocked(createAdminEmergencySource);
const mockedGet = vi.mocked(getAdminEmergencySources);
const mockedUpdate = vi.mocked(updateAdminEmergencySource);
const metadata = { page: 0, size: 20, totalElements: 1, totalPages: 1, hasNext: false };
const source = {
  id: "source-1",
  sourceName: "Service public",
  authority: "Autorité publique",
  sourceUrl: "https://example.invalid/source",
  officialReference: "REF-1",
  isActive: true,
  createdAt: "2026-12-01T12:00:00Z",
};

function renderPage() {
  return render(<LocaleProvider><EmergencySourcesPage /></LocaleProvider>);
}

describe("EmergencySourcesPage", () => {
  beforeEach(() => {
    mockedCreate.mockReset().mockResolvedValue(source);
    mockedGet.mockReset().mockResolvedValue({ content: [source], page: metadata });
    mockedUpdate.mockReset().mockResolvedValue(source);
  });

  it("charge les champs prévus par le contrat et le tri par défaut", async () => {
    renderPage();
    expect(screen.getByRole("status")).toBeInTheDocument();
    expect(await screen.findByText("Service public")).toBeInTheDocument();
    expect(screen.getByText("Autorité publique")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: source.sourceUrl })).toHaveAttribute("href", source.sourceUrl);
    expect(screen.getByText("REF-1")).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Active" })).toBeInTheDocument();
    expect(mockedGet).toHaveBeenCalledWith({ page: 0, size: 20, sort: "sourceName,asc" });
  });

  it("transmet le filtre actif et les tris autorisés", async () => {
    renderPage();
    await screen.findByText("Service public");
    fireEvent.change(screen.getByRole("combobox", { name: "Filtrer par état" }), { target: { value: "false" } });
    await waitFor(() => expect(mockedGet).toHaveBeenLastCalledWith({ page: 0, size: 20, sort: "sourceName,asc", active: false }));
    fireEvent.change(screen.getByRole("combobox", { name: "Trier par" }), { target: { value: "authority,desc" } });
    await waitFor(() => expect(mockedGet).toHaveBeenLastCalledWith({ page: 0, size: 20, sort: "authority,desc", active: false }));
  });

  it("crée une source avec les champs du contrat", async () => {
    renderPage();
    await screen.findByText("Service public");
    fireEvent.click(screen.getByRole("button", { name: "Ajouter une source" }));
    fireEvent.change(screen.getByRole("textbox", { name: "Nom de la source" }), { target: { value: "Nouvelle source" } });
    fireEvent.change(screen.getByRole("textbox", { name: "Autorité" }), { target: { value: "Autorité nationale" } });
    fireEvent.change(screen.getByRole("textbox", { name: "Adresse URL" }), { target: { value: "https://example.invalid/new" } });
    fireEvent.change(screen.getByRole("textbox", { name: "Référence officielle" }), { target: { value: "REF-NEW" } });
    fireEvent.click(screen.getByRole("button", { name: "Enregistrer" }));
    await waitFor(() => expect(mockedCreate).toHaveBeenCalledWith({
      sourceName: "Nouvelle source",
      authority: "Autorité nationale",
      sourceUrl: "https://example.invalid/new",
      officialReference: "REF-NEW",
      isActive: true,
    }));
  });

  it("modifie une source et active/désactive via PATCH", async () => {
    renderPage();
    await screen.findByText("Service public");
    fireEvent.click(screen.getByRole("button", { name: "Modifier" }));
    fireEvent.change(screen.getByRole("textbox", { name: "Nom de la source" }), { target: { value: "Source modifiée" } });
    fireEvent.click(screen.getByRole("button", { name: "Enregistrer" }));
    await waitFor(() => expect(mockedUpdate).toHaveBeenCalledWith("source-1", {
      sourceName: "Source modifiée",
      authority: "Autorité publique",
      sourceUrl: "https://example.invalid/source",
      officialReference: "REF-1",
      isActive: true,
    }));
    await waitFor(() => expect(mockedGet).toHaveBeenCalledTimes(2));
    fireEvent.click(await screen.findByRole("button", { name: "Désactiver" }));
    await waitFor(() => expect(mockedUpdate).toHaveBeenLastCalledWith("source-1", {
      sourceName: "Service public",
      authority: "Autorité publique",
      sourceUrl: "https://example.invalid/source",
      officialReference: "REF-1",
      isActive: false,
    }));
  });

  it("affiche l’état vide et une erreur API avec réessai", async () => {
    mockedGet.mockResolvedValueOnce({ content: [], page: { ...metadata, totalElements: 0, totalPages: 0 } });
    const { unmount } = renderPage();
    expect(await screen.findByText("Aucune source ne correspond aux critères ou n’est renvoyée par le serveur.")).toBeInTheDocument();
    unmount();
    mockedGet.mockRejectedValueOnce(new ApiError("request", 404)).mockResolvedValueOnce({ content: [source], page: metadata });
    renderPage();
    expect(await screen.findByText("Le serveur ne propose pas encore cette API (ou cette route). Réessayez plus tard.")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Réessayer" }));
    expect(await screen.findByText("Service public")).toBeInTheDocument();
  });
});
