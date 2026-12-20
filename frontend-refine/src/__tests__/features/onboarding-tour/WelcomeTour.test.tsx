import { describe, it, expect, vi, beforeEach } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { WelcomeTour } from "@/features/onboarding-tour/components/WelcomeTour";
import { buildTourSteps } from "@/features/onboarding-tour/tourSteps";

const { state, finish, modules } = vi.hoisted(() => ({
  state: vi.fn(),
  finish: vi.fn(),
  modules: vi.fn(),
}));

vi.mock("@/features/onboarding-tour/service", () => ({
  OnboardingTourService: { state, finish },
}));
vi.mock("@/features/identity/modules/hooks/useCompanyModules", () => ({
  useActiveCompanyModules: () => modules(),
}));
vi.mock("next/navigation", () => ({ useRouter: () => ({ push: vi.fn() }) }));

function withModules(enabled: string[]) {
  modules.mockReturnValue({
    enabledModules: enabled,
    isEnabled: (m: string) => enabled.includes(m),
  });
}

function renderTour() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <WelcomeTour />
    </QueryClientProvider>,
  );
}

describe("buildTourSteps", () => {
  it("com Canais começa pelo WhatsApp", () => {
    const ids = buildTourSteps(true).map((s) => s.id);
    expect(ids).toEqual(["welcome", "whatsapp", "person", "inbox", "done"]);
  });

  it("sem Canais vai direto a pessoa e atendimento", () => {
    const ids = buildTourSteps(false).map((s) => s.id);
    expect(ids).toEqual(["welcome", "person", "inbox", "done"]);
    expect(buildTourSteps(false)[1].title).toBe("1. Cadastre uma pessoa");
  });
});

describe("WelcomeTour", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    finish.mockResolvedValue({ completed: true });
  });

  it("não aparece para quem já concluiu", async () => {
    withModules(["CHANNELS"]);
    state.mockResolvedValue({ completed: true });
    renderTour();

    await waitFor(() => expect(state).toHaveBeenCalled());
    expect(screen.queryByTestId("welcome-tour")).toBeNull();
  });

  it("percorre as etapas com Canais e salva como concluído", async () => {
    withModules(["CHANNELS", "INBOX"]);
    state.mockResolvedValue({ completed: false });
    renderTour();

    expect(await screen.findByText("Boas-vindas ao CRM!")).toBeTruthy();
    expect(screen.getByText("1 de 5")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Próximo" }));
    expect(screen.getByText("1. Conecte o WhatsApp")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Próximo" }));
    fireEvent.click(screen.getByRole("button", { name: "Próximo" }));
    fireEvent.click(screen.getByRole("button", { name: "Próximo" }));
    fireEvent.click(screen.getByRole("button", { name: "Concluir" }));

    await waitFor(() => expect(finish).toHaveBeenCalledWith(false));
    await waitFor(() => expect(screen.queryByTestId("welcome-tour")).toBeNull());
  });

  it("sem Canais não fala do WhatsApp", async () => {
    withModules(["INBOX"]);
    state.mockResolvedValue({ completed: false });
    renderTour();

    await screen.findByText("Boas-vindas ao CRM!");
    fireEvent.click(screen.getByRole("button", { name: "Próximo" }));
    expect(screen.getByText("1. Cadastre uma pessoa")).toBeTruthy();
    expect(screen.queryByText(/WhatsApp/)).toBeNull();
  });

  it("pular salva como pulado", async () => {
    withModules([]);
    state.mockResolvedValue({ completed: false });
    renderTour();

    await screen.findByText("Boas-vindas ao CRM!");
    fireEvent.click(screen.getByRole("button", { name: "Pular" }));

    await waitFor(() => expect(finish).toHaveBeenCalledWith(true));
  });
});
