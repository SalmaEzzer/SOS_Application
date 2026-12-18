import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AuthProvider } from "../app/AuthProvider";
import { LocaleProvider } from "../app/LocaleProvider";
import { ApiError } from "../services/httpClient";
import { getAdminStats } from "../services/adminStats";
import { DashboardPage } from "./DashboardPage";

vi.mock("../services/adminStats", () => ({ getAdminStats: vi.fn() }));

const mockedGetAdminStats = vi.mocked(getAdminStats);

function renderPage() {
  return render(<AuthProvider><LocaleProvider><MemoryRouter><DashboardPage /></MemoryRouter></LocaleProvider></AuthProvider>);
}

describe("DashboardPage", () => {
  beforeEach(() => mockedGetAdminStats.mockReset());

  it("affiche uniquement les indicateurs reçus selon le contrat", async () => {
    mockedGetAdminStats.mockResolvedValue({
      resourcesByStatus: { PUBLISHED: 3, DRAFT: 1 },
      pendingProposals: 2,
      openReports: 4,
      emergencyContactsToVerify: 5,
    });
    renderPage();

    expect(screen.getByRole("status")).toBeInTheDocument();
    expect(await screen.findByText("Ressources · PUBLISHED")).toBeInTheDocument();
    expect(screen.getByText("Ressources · DRAFT")).toBeInTheDocument();
    expect(screen.getByText("Propositions en attente")).toBeInTheDocument();
    expect(screen.getByText("Signalements ouverts")).toBeInTheDocument();
    expect(screen.getByText("Contacts d’urgence à vérifier")).toBeInTheDocument();
    expect(screen.getByText("5")).toBeInTheDocument();
  });

  it("n’invente pas de compteurs lorsque le serveur omet des indicateurs", async () => {
    mockedGetAdminStats.mockResolvedValue({ pendingProposals: 0 });
    renderPage();

    expect(await screen.findByText("Propositions en attente")).toBeInTheDocument();
    expect(screen.queryByText("Ressources · PUBLISHED")).not.toBeInTheDocument();
    expect(screen.queryByText("Signalements ouverts")).not.toBeInTheDocument();
    expect(screen.queryByText("Contacts d’urgence à vérifier")).not.toBeInTheDocument();
  });

  it("signale l’absence de route et permet de réessayer", async () => {
    mockedGetAdminStats.mockRejectedValueOnce(new ApiError("request", 404)).mockResolvedValueOnce({ pendingProposals: 2 });
    renderPage();

    expect(await screen.findByText("L’API des statistiques n’est pas encore disponible sur le serveur.")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Réessayer" }));
    expect(await screen.findByText("Propositions en attente")).toBeInTheDocument();
    expect(mockedGetAdminStats).toHaveBeenCalledTimes(2);
  });

  it("affiche l’état vide pour une réponse sans indicateurs", async () => {
    mockedGetAdminStats.mockResolvedValue({});
    renderPage();
    expect(await screen.findByText("Aucune statistique fournie")).toBeInTheDocument();
  });
});
