import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import * as React from "react";
import AgentConfigPage from "@/app/(dashboard)/settings/agent-config/page";
import type { AgentConfig } from "@/features/automation/ai/types/ai.types";

const { state, mutateMock } = vi.hoisted(() => ({
  state: { config: null as unknown, types: [] as Array<{ active: boolean; hostIds: string[] }> },
  mutateMock: vi.fn(),
}));

vi.mock("@/features/automation/ai/components/AiWalletCard", () => ({ AiWalletCard: () => null }));
vi.mock("@/features/automation/ai/components/AiCredentialsCard", () => ({
  AiCredentialsCard: () => null,
}));
vi.mock("@/features/automation/ai/components/AiGovernanceCard", () => ({
  AiGovernanceCard: () => null,
}));
vi.mock("@/features/automation/ai/hooks/useAi", () => ({
  useAiPermissions: () => ({ canManageAgentConfig: true }),
  useAgentConfig: () => ({ data: state.config, isLoading: false }),
  useUpdateAgentConfig: () => ({ mutate: mutateMock, isPending: false }),
}));

vi.mock("@/features/automation/ai/hooks/useAiModels", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/features/automation/ai/hooks/useAiModels")>()),
  useAiModels: () => ({ data: { models: ["gpt-4o-mini", "gpt-4o"], fromKey: true } }),
}));

vi.mock("@/features/identity/auth/hooks/useAuth", () => ({
  useAuth: () => ({ user: { companyId: "c1" } }),
}));

vi.mock("@/features/sales/scheduling/hooks/useScheduling", () => ({
  useAppointmentTypes: () => ({ data: state.types, isSuccess: true }),
}));

vi.mock("next/link", () => ({
  default: ({ href, children }: { href: string; children: React.ReactNode }) => (
    <a href={href}>{children}</a>
  ),
}));

vi.mock("@/components/common/PageTitle", () => ({
  PageTitle: ({ children }: { children: React.ReactNode }) => <h1>{children}</h1>,
}));

const legacy: AgentConfig = {
  id: "1",
  aiEnabled: true,
  allowAutoReply: true,
  systemPrompt: "Você é a recepcionista da clínica.",
  model: null,
  temperature: null,
  maxTokens: null,
  cooldownMinutes: 5,
  maxChars: 500,
  updatedAt: null,
  voiceReplyMode: "MIRROR",
  identity: { name: null, description: null, persona: null },
  behavior: { objective: null, tone: null, rules: [], instructions: [] },
  conversation: {
    cooldownMinutes: 5,
    maxChars: 500,
    voiceReplyMode: "MIRROR",
    memory: { enabled: false },
  },
  tools: { humanTransferEnabled: false },
  usesLegacyPrompt: true,
};

describe("Configuração do agente — nova arquitetura", () => {
  beforeEach(() => {
    mutateMock.mockReset();
    state.config = legacy;
    state.types = [];
  });

  it("avisa que o agente não agenda quando não há tipo de consulta com profissional", () => {
    state.types = [{ active: true, hostIds: [] }];
    render(<AgentConfigPage />);
    expect(screen.getByRole("alert").textContent).toMatch(/não consegue marcar horários/);
    expect(screen.getByRole("link", { name: "Configurar agenda" }).getAttribute("href")).toBe(
      "/settings/agenda",
    );
  });

  it("não mostra o aviso quando a agenda está configurada", () => {
    state.types = [{ active: true, hostIds: ["u1"] }];
    render(<AgentConfigPage />);
    expect(screen.queryByRole("alert")).toBeNull();
  });

  it("mostra só os ajustes da empresa e leva a persona para a lista de agentes", () => {
    render(<AgentConfigPage />);
    for (const title of ["Quem o agente é", "Ferramentas", "Modelo", "Conversação"]) {
      expect(screen.getAllByText(title).length).toBeGreaterThan(0);
    }
    expect(screen.queryByText("Identidade")).toBeNull();
    expect(screen.queryByText("Prompt legado")).toBeNull();
    expect(screen.getByRole("link", { name: "Abrir os agentes de IA" }).getAttribute("href")).toBe(
      "/settings/agents",
    );
  });

  it("salva os ajustes sem apagar a persona antiga", () => {
    render(<AgentConfigPage />);

    fireEvent.click(screen.getByLabelText("Memória"));
    fireEvent.click(screen.getByRole("button", { name: /Salvar configuração/ }));

    expect(mutateMock).toHaveBeenCalledTimes(1);
    const request = mutateMock.mock.calls[0][0];
    expect(request.memoryEnabled).toBe(true);
    expect(request.systemPrompt).toBe("Você é a recepcionista da clínica.");
  });

  it("o modelo é escolhido numa lista; sem modelo, mostra o padrão do provedor", () => {
    render(<AgentConfigPage />);
    expect(screen.getByRole("combobox", { name: "Modelo" }).textContent).toContain(
      "Padrão do provedor",
    );
  });

  it("um modelo fora da lista continua aparecendo no combobox", () => {
    state.config = { ...(state.config as AgentConfig), model: "gpt-3.5-turbo" };
    render(<AgentConfigPage />);
    expect(screen.getByRole("combobox", { name: "Modelo" }).textContent).toContain("gpt-3.5-turbo");
  });

  it("sem alterações, o botão salvar fica desabilitado", () => {
    render(<AgentConfigPage />);
    expect(
      (screen.getByRole("button", { name: /Salvar configuração/ }) as HTMLButtonElement).disabled,
    ).toBe(true);
  });
});
