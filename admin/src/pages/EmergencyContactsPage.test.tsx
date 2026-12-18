import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { LocaleProvider } from "../app/LocaleProvider";
import { ApiError } from "../services/httpClient";
import { getAdminCities } from "../services/adminCities";
import { getAdminRegions } from "../services/adminRegions";
import { getAdminEmergencySources } from "../services/adminEmergencySources";
import {
  changeAdminEmergencyContactStatus,
  createAdminEmergencyContact,
  getAdminEmergencyContacts,
  getEmergencyServices,
  updateAdminEmergencyContact,
  verifyAdminEmergencyContact,
} from "../services/adminEmergencyContacts";
import { EmergencyContactsPage } from "./EmergencyContactsPage";

vi.mock("../services/adminCities", () => ({ getAdminCities: vi.fn() }));
vi.mock("../services/adminRegions", () => ({ getAdminRegions: vi.fn() }));
vi.mock("../services/adminEmergencySources", () => ({ getAdminEmergencySources: vi.fn() }));
vi.mock("../services/adminEmergencyContacts", () => ({
  changeAdminEmergencyContactStatus: vi.fn(),
  createAdminEmergencyContact: vi.fn(),
  getAdminEmergencyContacts: vi.fn(),
  getEmergencyServices: vi.fn(),
  updateAdminEmergencyContact: vi.fn(),
  verifyAdminEmergencyContact: vi.fn(),
}));

const mockedGetCities = vi.mocked(getAdminCities);
const mockedGetRegions = vi.mocked(getAdminRegions);
const mockedGetSources = vi.mocked(getAdminEmergencySources);
const mockedCreate = vi.mocked(createAdminEmergencyContact);
const mockedGetContacts = vi.mocked(getAdminEmergencyContacts);
const mockedGetServices = vi.mocked(getEmergencyServices);
const mockedUpdate = vi.mocked(updateAdminEmergencyContact);
const mockedVerify = vi.mocked(verifyAdminEmergencyContact);
const mockedChangeStatus = vi.mocked(changeAdminEmergencyContactStatus);
const metadata = { page: 0, size: 20, totalElements: 1, totalPages: 1, hasNext: false };
const region = {
  id: "region-1",
  code: "R1",
  isActive: true,
  translations: [{ locale: "fr-MA" as const, name: "Région Nord" }, { locale: "ar-MA" as const, name: "المنطقة الشمالية" }],
};
const city = {
  id: "city-1",
  code: "C1",
  isActive: true,
  translations: [{ locale: "fr-MA" as const, name: "Ville Nord" }, { locale: "ar-MA" as const, name: "المدينة الشمالية" }],
};
const service = { id: "service-1", code: "POLICE", name: "Police", description: null };
const source = {
  id: "source-1",
  sourceName: "Service public",
  authority: "Autorité publique",
  sourceUrl: null,
  officialReference: null,
  isActive: true,
  createdAt: "2026-12-01T12:00:00Z",
};
const contact = {
  id: "contact-1",
  phoneNumber: "+212 500 000 000",
  publicationStatus: "DRAFT" as const,
  moderationStatus: "PENDING" as const,
  verificationStatus: "UNVERIFIED" as const,
  validUntil: null,
};

function renderPage() {
  return render(<LocaleProvider><EmergencyContactsPage /></LocaleProvider>);
}

describe("EmergencyContactsPage", () => {
  beforeEach(() => {
    mockedGetCities.mockReset().mockResolvedValue({ content: [city], page: metadata });
    mockedGetRegions.mockReset().mockResolvedValue({ content: [region], page: metadata });
    mockedGetSources.mockReset().mockResolvedValue({ content: [source], page: metadata });
    mockedCreate.mockReset().mockResolvedValue(contact);
    mockedGetContacts.mockReset().mockResolvedValue({ content: [contact], page: metadata });
    mockedGetServices.mockReset().mockResolvedValue([service]);
    mockedUpdate.mockReset().mockResolvedValue(contact);
    mockedVerify.mockReset().mockResolvedValue(contact);
    mockedChangeStatus.mockReset().mockResolvedValue(contact);
  });

  it("charge les champs du schéma et affiche séparément les trois statuts", async () => {
    renderPage();
    expect(screen.getByRole("status")).toBeInTheDocument();
    expect(await screen.findByText("+212 500 000 000")).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Brouillon" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "En attente" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Non vérifié" })).toBeInTheDocument();
    expect(screen.getByRole("columnheader", { name: "Publication" })).toBeInTheDocument();
    expect(screen.getByRole("columnheader", { name: "Modération" })).toBeInTheDocument();
    expect(screen.getByRole("columnheader", { name: "Vérification" })).toBeInTheDocument();
    expect(mockedGetContacts).toHaveBeenCalledWith({ page: 0, size: 20, sort: "createdAt,desc" });
  });

  it("transmet les filtres et le tri documentés", async () => {
    renderPage();
    await screen.findByText("+212 500 000 000");
    fireEvent.change(screen.getByRole("combobox", { name: "Filtrer par région" }), { target: { value: "region-1" } });
    await waitFor(() => expect(mockedGetContacts).toHaveBeenLastCalledWith({ page: 0, size: 20, sort: "createdAt,desc", regionId: "region-1" }));
    fireEvent.change(screen.getByRole("combobox", { name: "Filtrer par service" }), { target: { value: "service-1" } });
    fireEvent.change(screen.getByRole("combobox", { name: "Publication" }), { target: { value: "PUBLISHED" } });
    fireEvent.change(screen.getByRole("combobox", { name: "Modération" }), { target: { value: "APPROVED" } });
    fireEvent.change(screen.getByRole("combobox", { name: "Vérification" }), { target: { value: "VERIFIED" } });
    fireEvent.change(screen.getByRole("combobox", { name: "Trier par" }), { target: { value: "validUntil,asc" } });
    await waitFor(() => expect(mockedGetContacts).toHaveBeenLastCalledWith({
      page: 0,
      size: 20,
      sort: "validUntil,asc",
      regionId: "region-1",
      serviceId: "service-1",
      publicationStatus: "PUBLISHED",
      moderationStatus: "APPROVED",
      verificationStatus: "VERIFIED",
    }));
  });

  it("crée un contact avec uniquement les champs du corps OpenAPI", async () => {
    renderPage();
    await screen.findByText("+212 500 000 000");
    fireEvent.click(screen.getByRole("button", { name: "Ajouter un contact" }));
    fireEvent.change(screen.getByRole("combobox", { name: "Région" }), { target: { value: "region-1" } });
    await screen.findByRole("option", { name: "Ville Nord" });
    fireEvent.change(screen.getByRole("combobox", { name: "Service d’urgence" }), { target: { value: "service-1" } });
    fireEvent.change(screen.getByRole("combobox", { name: "Ville (facultative)" }), { target: { value: "city-1" } });
    fireEvent.change(screen.getByRole("textbox", { name: "Numéro de téléphone" }), { target: { value: "+212 600 000 000" } });
    fireEvent.click(screen.getByRole("button", { name: "Enregistrer" }));
    await waitFor(() => expect(mockedCreate).toHaveBeenCalledWith({
      serviceId: "service-1",
      regionId: "region-1",
      cityId: "city-1",
      phoneNumber: "+212 600 000 000",
    }));
  });

  it("modifie le contact par PATCH sans publier automatiquement", async () => {
    renderPage();
    await screen.findByText("+212 500 000 000");
    fireEvent.click(screen.getByRole("button", { name: "Modifier" }));
    expect(screen.getByText("Le contrat de réponse ne renvoie pas les identifiants de région, ville ou service. Sélectionnez les relations à conserver avant d’enregistrer.")).toBeInTheDocument();
    fireEvent.change(screen.getByRole("combobox", { name: "Région" }), { target: { value: "region-1" } });
    fireEvent.change(screen.getByRole("combobox", { name: "Service d’urgence" }), { target: { value: "service-1" } });
    fireEvent.change(screen.getByRole("textbox", { name: "Numéro de téléphone" }), { target: { value: "+212 700 000 000" } });
    fireEvent.click(screen.getByRole("button", { name: "Enregistrer" }));
    await waitFor(() => expect(mockedUpdate).toHaveBeenCalledWith("contact-1", {
      serviceId: "service-1",
      regionId: "region-1",
      cityId: null,
      phoneNumber: "+212 700 000 000",
    }));
    expect(screen.queryByRole("button", { name: "Publier" })).not.toBeInTheDocument();
  });

  it("enregistre une vérification avec les champs OpenAPI et recharge les statuts", async () => {
    renderPage();
    await screen.findByText("+212 500 000 000");
    fireEvent.click(screen.getByRole("button", { name: "Vérifier" }));
    fireEvent.change(screen.getByRole("combobox", { name: "Source officielle active" }), { target: { value: "source-1" } });
    fireEvent.change(screen.getByRole("combobox", { name: "Résultat de la vérification" }), { target: { value: "CONFIRMED" } });
    fireEvent.change(screen.getByLabelText("Vérifié le"), { target: { value: "2026-12-01T10:00" } });
    fireEvent.change(screen.getByLabelText("Valide jusqu’au"), { target: { value: "2027-01-01T10:00" } });
    fireEvent.change(screen.getByRole("textbox", { name: "Référence de vérification (facultative)" }), { target: { value: "REF-CHECK" } });
    fireEvent.click(screen.getByRole("button", { name: "Enregistrer la vérification" }));
    await waitFor(() => expect(mockedVerify).toHaveBeenCalledWith("contact-1", {
      officialSourceId: "source-1",
      outcome: "CONFIRMED",
      checkedAt: new Date("2026-12-01T10:00").toISOString(),
      validUntil: new Date("2027-01-01T10:00").toISOString(),
      referenceNote: "REF-CHECK",
    }));
    await waitFor(() => expect(mockedGetContacts).toHaveBeenCalledTimes(2));
  });

  it("applique les statuts de publication autorisés et bloque une publication non éligible", async () => {
    renderPage();
    await screen.findByText("+212 500 000 000");
    fireEvent.click(screen.getByRole("button", { name: "Workflow" }));
    const statusSelect = screen.getAllByRole("combobox", { name: "Publication" })[0]!;
    fireEvent.change(statusSelect as HTMLSelectElement, { target: { value: "PUBLISHED" } });
    expect(statusSelect.querySelector('option[value="PUBLISHED"]')).toBeDisabled();
    fireEvent.change(statusSelect as HTMLSelectElement, { target: { value: "SUSPENDED" } });
    fireEvent.change(screen.getByRole("textbox", { name: "Raison du changement" }), { target: { value: "Suspension demandée" } });
    fireEvent.click(screen.getByRole("button", { name: "Confirmer le changement" }));
    await waitFor(() => expect(mockedChangeStatus).toHaveBeenCalledWith("contact-1", {
      publicationStatus: "SUSPENDED",
      moderationStatus: "PENDING",
      verificationStatus: "UNVERIFIED",
      reason: "Suspension demandée",
    }));
  });

  it("affiche le conflit renvoyé par le backend lors d’un changement de statut", async () => {
    mockedChangeStatus.mockRejectedValueOnce(new ApiError("unknown", 409));
    renderPage();
    await screen.findByText("+212 500 000 000");
    fireEvent.click(screen.getByRole("button", { name: "Workflow" }));
    fireEvent.change(screen.getAllByRole("combobox", { name: "Publication" })[0]!, { target: { value: "ARCHIVED" } });
    fireEvent.change(screen.getByRole("textbox", { name: "Raison du changement" }), { target: { value: "Fin de validité" } });
    fireEvent.click(screen.getByRole("button", { name: "Confirmer le changement" }));
    expect(await screen.findByRole("heading", { name: "Changement de statut refusé" })).toBeInTheDocument();
    expect(screen.getByText("Les conditions ne sont plus réunies ou le serveur a refusé cette transition. Rechargez la liste et vérifiez les statuts du contact.")).toBeInTheDocument();
  });

  it("affiche l’état vide et une erreur API avec réessai", async () => {
    mockedGetContacts.mockResolvedValueOnce({ content: [], page: { ...metadata, totalElements: 0, totalPages: 0 } });
    const { unmount } = renderPage();
    expect(await screen.findByText("Aucun contact ne correspond aux filtres ou n’est renvoyé par le serveur.")).toBeInTheDocument();
    unmount();
    mockedGetContacts.mockRejectedValueOnce(new ApiError("request", 404)).mockResolvedValueOnce({ content: [contact], page: metadata });
    renderPage();
    expect(await screen.findByText("Le serveur ne propose pas encore cette API (ou cette route). Réessayez plus tard.")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Réessayer" }));
    expect(await screen.findByText("+212 500 000 000")).toBeInTheDocument();
  });
});
