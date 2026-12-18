import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { LocaleProvider } from "../app/LocaleProvider";
import { ApiError } from "../services/httpClient";
import { createAdminRegion, getAdminRegions, updateAdminRegion } from "../services/adminRegions";
import { RegionsPage } from "./RegionsPage";

vi.mock("../services/adminRegions", () => ({
  createAdminRegion: vi.fn(),
  getAdminRegions: vi.fn(),
  updateAdminRegion: vi.fn(),
}));

const mockedCreate = vi.mocked(createAdminRegion);
const mockedGet = vi.mocked(getAdminRegions);
const mockedUpdate = vi.mocked(updateAdminRegion);
const metadata = { page: 0, size: 20, totalElements: 1, totalPages: 1, hasNext: false };
const region = {
  id: "region-1",
  code: "R1",
  isActive: true,
  translations: [
    { locale: "fr-MA" as const, name: "Région Nord" },
    { locale: "ar-MA" as const, name: "المنطقة الشمالية" },
  ],
};

function renderPage() {
  return render(<LocaleProvider><RegionsPage /></LocaleProvider>);
}

describe("RegionsPage", () => {
  beforeEach(() => {
    mockedCreate.mockReset().mockResolvedValue(region);
    mockedGet.mockReset().mockResolvedValue({ content: [region], page: metadata });
    mockedUpdate.mockReset().mockResolvedValue(region);
  });

  it("charge les régions et utilise la pagination et le tri du contrat", async () => {
    renderPage();
    expect(screen.getByRole("status")).toBeInTheDocument();
    expect(await screen.findByText("Région Nord")).toBeInTheDocument();
    expect(screen.getByText("المنطقة الشمالية")).toBeInTheDocument();
    expect(screen.getByText("R1")).toBeInTheDocument();
    expect(mockedGet).toHaveBeenCalledWith({ page: 0, size: 20, sort: "name,asc" });
  });

  it("crée une région avec les traductions saisies", async () => {
    renderPage();
    await screen.findByText("Région Nord");
    fireEvent.click(screen.getByRole("button", { name: "Créer une région" }));
    fireEvent.change(screen.getByRole("textbox", { name: "Code" }), { target: { value: "R2" } });
    fireEvent.change(screen.getByRole("textbox", { name: "Nom en français" }), { target: { value: "Région Sud" } });
    fireEvent.change(screen.getByRole("textbox", { name: "Nom en arabe" }), { target: { value: "المنطقة الجنوبية" } });
    fireEvent.click(screen.getByRole("button", { name: "Enregistrer" }));
    await waitFor(() => expect(mockedCreate).toHaveBeenCalledWith({
      code: "R2",
      isActive: true,
      translations: [
        { locale: "fr-MA", name: "Région Sud" },
        { locale: "ar-MA", name: "المنطقة الجنوبية" },
      ],
    }));
    await waitFor(() => expect(mockedGet).toHaveBeenCalledTimes(2));
  });

  it("modifie une région et envoie le statut seul pour l’activation", async () => {
    renderPage();
    await screen.findByText("Région Nord");
    fireEvent.click(screen.getByRole("button", { name: "Modifier" }));
    fireEvent.change(screen.getByRole("textbox", { name: "Nom en français" }), { target: { value: "Région mise à jour" } });
    fireEvent.click(screen.getByRole("button", { name: "Enregistrer" }));
    await waitFor(() => expect(mockedUpdate).toHaveBeenCalledWith("region-1", {
      code: "R1",
      isActive: true,
      translations: [
        { locale: "fr-MA", name: "Région mise à jour" },
        { locale: "ar-MA", name: "المنطقة الشمالية" },
      ],
    }));
    await waitFor(() => expect(mockedGet).toHaveBeenCalledTimes(2));
    fireEvent.click(await screen.findByRole("button", { name: "Désactiver" }));
    await waitFor(() => expect(mockedUpdate).toHaveBeenLastCalledWith("region-1", { isActive: false }));
  });

  it("affiche l’état vide lorsque le serveur ne renvoie aucune région", async () => {
    mockedGet.mockResolvedValue({ content: [], page: { ...metadata, totalElements: 0, totalPages: 0 } });
    renderPage();
    expect(await screen.findByText("Aucune région n’est renvoyée par le serveur.")).toBeInTheDocument();
  });

  it("affiche une erreur API et permet de réessayer", async () => {
    mockedGet.mockRejectedValueOnce(new ApiError("request", 404)).mockResolvedValueOnce({ content: [region], page: metadata });
    renderPage();
    expect(await screen.findByText("Le serveur ne propose pas encore cette API (ou cette route). Réessayez plus tard.")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Réessayer" }));
    expect(await screen.findByText("Région Nord")).toBeInTheDocument();
  });
});
