import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { LocaleProvider } from "../app/LocaleProvider";
import { ApiError } from "../services/httpClient";
import { createAdminCity, getAdminCities, updateAdminCity } from "../services/adminCities";
import { getAdminRegions } from "../services/adminRegions";
import { CitiesPage } from "./CitiesPage";

vi.mock("../services/adminCities", () => ({
  createAdminCity: vi.fn(),
  getAdminCities: vi.fn(),
  updateAdminCity: vi.fn(),
}));
vi.mock("../services/adminRegions", () => ({ getAdminRegions: vi.fn() }));

const mockedCreate = vi.mocked(createAdminCity);
const mockedGet = vi.mocked(getAdminCities);
const mockedUpdate = vi.mocked(updateAdminCity);
const mockedGetRegions = vi.mocked(getAdminRegions);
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
const city = {
  id: "city-1",
  code: "C1",
  isActive: true,
  translations: [
    { locale: "fr-MA" as const, name: "Ville Nord" },
    { locale: "ar-MA" as const, name: "المدينة الشمالية" },
  ],
};

function renderPage() {
  return render(<LocaleProvider><CitiesPage /></LocaleProvider>);
}

describe("CitiesPage", () => {
  beforeEach(() => {
    mockedCreate.mockReset().mockResolvedValue(city);
    mockedGet.mockReset().mockResolvedValue({ content: [city], page: metadata });
    mockedUpdate.mockReset().mockResolvedValue(city);
    mockedGetRegions.mockReset().mockResolvedValue({ content: [region], page: metadata });
  });

  it("charge les villes avec page, taille et tri contractuels", async () => {
    renderPage();
    expect(screen.getByRole("status")).toBeInTheDocument();
    expect(await screen.findByText("Ville Nord")).toBeInTheDocument();
    expect(screen.getByText("المدينة الشمالية")).toHaveAttribute("dir", "rtl");
    expect(screen.getByText("C1")).toBeInTheDocument();
    expect(mockedGet).toHaveBeenCalledWith({ page: 0, size: 20, sort: "name,asc" });
    expect(screen.getByText("Région non fournie par l’API")).toBeInTheDocument();
  });

  it("applique les filtres région/statut et les tris documentés", async () => {
    renderPage();
    await screen.findByText("Ville Nord");
    fireEvent.change(screen.getByRole("combobox", { name: "Filtrer par région" }), { target: { value: "region-1" } });
    await waitFor(() => expect(mockedGet).toHaveBeenLastCalledWith({ page: 0, size: 20, sort: "name,asc", regionId: "region-1" }));
    expect(await screen.findByText("Région Nord")).toBeInTheDocument();
    fireEvent.change(screen.getByRole("combobox", { name: "Filtrer par statut" }), { target: { value: "false" } });
    await waitFor(() => expect(mockedGet).toHaveBeenLastCalledWith({ page: 0, size: 20, sort: "name,asc", regionId: "region-1", active: false }));
    fireEvent.change(screen.getByRole("combobox", { name: "Trier par" }), { target: { value: "code,desc" } });
    await waitFor(() => expect(mockedGet).toHaveBeenLastCalledWith({ page: 0, size: 20, sort: "code,desc", regionId: "region-1", active: false }));
  });

  it("crée une ville avec la région et les traductions saisies", async () => {
    renderPage();
    await screen.findByText("Ville Nord");
    fireEvent.click(screen.getByRole("button", { name: "Créer une ville" }));
    fireEvent.change(screen.getByRole("combobox", { name: "Région" }), { target: { value: "region-1" } });
    fireEvent.change(screen.getByRole("textbox", { name: "Code" }), { target: { value: "C2" } });
    fireEvent.change(screen.getByRole("textbox", { name: "Nom en français" }), { target: { value: "Ville Sud" } });
    fireEvent.change(screen.getByRole("textbox", { name: "Nom en arabe" }), { target: { value: "المدينة الجنوبية" } });
    fireEvent.click(screen.getByRole("button", { name: "Enregistrer" }));
    await waitFor(() => expect(mockedCreate).toHaveBeenCalledWith({
      regionId: "region-1",
      code: "C2",
      isActive: true,
      translations: [
        { locale: "fr-MA", name: "Ville Sud" },
        { locale: "ar-MA", name: "المدينة الجنوبية" },
      ],
    }));
  });

  it("modifie une ville et permet le changement de statut par PATCH", async () => {
    renderPage();
    await screen.findByText("Ville Nord");
    fireEvent.click(screen.getByRole("button", { name: "Modifier" }));
    fireEvent.change(screen.getByRole("combobox", { name: "Région" }), { target: { value: "region-1" } });
    fireEvent.change(screen.getByRole("textbox", { name: "Nom en français" }), { target: { value: "Ville mise à jour" } });
    fireEvent.click(screen.getByRole("button", { name: "Enregistrer" }));
    await waitFor(() => expect(mockedUpdate).toHaveBeenCalledWith("city-1", {
      regionId: "region-1",
      code: "C1",
      isActive: true,
      translations: [
        { locale: "fr-MA", name: "Ville mise à jour" },
        { locale: "ar-MA", name: "المدينة الشمالية" },
      ],
    }));
    await waitFor(() => expect(mockedGet).toHaveBeenCalledTimes(2));
    fireEvent.click(await screen.findByRole("button", { name: "Désactiver" }));
    fireEvent.change(screen.getByRole("combobox", { name: "Région" }), { target: { value: "region-1" } });
    fireEvent.click(screen.getByRole("button", { name: "Confirmer" }));
    await waitFor(() => expect(mockedUpdate).toHaveBeenLastCalledWith("city-1", { regionId: "region-1", isActive: false }));
  });

  it("affiche l’état vide et l’erreur API avec réessai", async () => {
    mockedGet.mockResolvedValueOnce({ content: [], page: { ...metadata, totalElements: 0, totalPages: 0 } });
    const { unmount } = renderPage();
    expect(await screen.findByText("Aucune ville ne correspond aux critères ou n’est renvoyée par le serveur.")).toBeInTheDocument();
    unmount();
    mockedGet.mockRejectedValueOnce(new ApiError("request", 404)).mockResolvedValueOnce({ content: [city], page: metadata });
    renderPage();
    expect(await screen.findByText("Le serveur ne propose pas encore cette API (ou cette route). Réessayez plus tard.")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Réessayer" }));
    expect(await screen.findByText("Ville Nord")).toBeInTheDocument();
  });
});
