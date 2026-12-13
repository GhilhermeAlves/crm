import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { AiCredentialsCard } from "@/features/automation/ai/components/AiCredentialsCard";

const { getMock, putMock } = vi.hoisted(() => ({ getMock: vi.fn(), putMock: vi.fn() }));

vi.mock("@/lib/api", () => ({
  default: { get: getMock, put: putMock, delete: vi.fn() },
}));

function renderCard() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <AiCredentialsCard />
    </QueryClientProvider>,
  );
}

const status = (over: object) => ({
  hasOwnKey: false,
  keyHint: null,
  validatedAt: null,
  platformKeyAllowed: false,
  source: "NONE",
  canManagePlatformAccess: false,
  ...over,
});

beforeEach(() => {
  getMock.mockReset();
  putMock.mockReset();
});

describe("AiCredentialsCard", () => {
  it("avisa que falta a chave e salva a chave colada", async () => {
    getMock.mockResolvedValue({ data: status({}) });
    putMock.mockResolvedValue({
      data: status({ hasOwnKey: true, keyHint: "sk-...1234", source: "COMPANY" }),
    });
    renderCard();

    expect(await screen.findByText("IA desligada: falta a chave")).toBeTruthy();
    expect(screen.queryByRole("switch")).toBeNull();

    fireEvent.change(screen.getByLabelText(/Colar a chave/), {
      target: { value: "sk-proj-teste-1234" },
    });
    fireEvent.click(screen.getByRole("button", { name: /Testar e salvar/ }));

    await waitFor(() =>
      expect(putMock).toHaveBeenCalledWith("/ai/credentials", { apiKey: "sk-proj-teste-1234" }),
    );
    expect(await screen.findByText("sk-...1234")).toBeTruthy();
  });

  it("mostra a liberação da chave da plataforma só para o dono do CRM", async () => {
    getMock.mockResolvedValue({
      data: status({ source: "PLATFORM", platformKeyAllowed: true, canManagePlatformAccess: true }),
    });
    renderCard();
    expect(await screen.findByRole("switch", { name: "Usar a chave da plataforma" })).toBeTruthy();
    expect(screen.getByText("Usando a chave da plataforma")).toBeTruthy();
  });
});
