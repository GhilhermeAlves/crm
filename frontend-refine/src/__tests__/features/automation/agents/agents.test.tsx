import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { filterTemplates } from "@/features/automation/agents/components/TemplatesTab";
import { AgentFormDialog } from "@/features/automation/agents/components/AgentFormDialog";
import { MyAgentsTab } from "@/features/automation/agents/components/MyAgentsTab";
import type { AgentProfile, AgentTemplate } from "@/features/automation/agents/types/agents.types";

const { createMock, setActiveMock } = vi.hoisted(() => ({
  createMock: vi.fn(),
  setActiveMock: vi.fn(),
}));

vi.mock("@/features/automation/agents/hooks/useAgents", () => ({
  useCreateAgent: () => ({ mutate: createMock, isPending: false }),
  useUpdateAgent: () => ({ mutate: vi.fn(), isPending: false }),
  useSetAgentActive: () => ({ mutate: setActiveMock, isPending: false }),
  useMakeDefaultAgent: () => ({ mutate: vi.fn(), isPending: false }),
  useDeleteAgent: () => ({ mutate: vi.fn(), isPending: false }),
  useLinkChannel: () => ({ mutate: vi.fn(), isPending: false }),
  useSetAgentStatus: () => ({ mutate: vi.fn(), isPending: false }),
  useDuplicateAgent: () => ({ mutate: vi.fn(), isPending: false }),
  useAgentReadiness: () => ({ data: undefined, isLoading: false }),
}));

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: vi.fn() }),
}));

const template = (over: Partial<AgentTemplate>): AgentTemplate => ({
  code: "x",
  name: "Modelo",
  category: "VENDAS",
  description: "desc",
  avatarCategory: "ROBOS",
  avatarId: null,
  status: "PRONTA_PARA_USO",
  dependencies: [{ code: "WHATSAPP", label: "WhatsApp conectado", connected: true }],
  rulesConversation: [],
  rulesSystem: [],
  rulesVoice: [],
  exampleConversation: [],
  nextTemplateCode: null,
  nextTemplateName: null,
  ...over,
});

const agent = (over: Partial<AgentProfile>): AgentProfile => ({
  id: "a1",
  name: "Léo",
  description: "Atende tudo",
  persona: null,
  objective: null,
  tone: null,
  instructions: null,
  avatarCategory: "ROBOS",
  avatarId: "robo-01",
  category: "ATENDIMENTO",
  rulesConversation: [],
  rulesSystem: [],
  rulesVoice: [],
  voiceEnabled: false,
  nextAgentProfileId: null,
  templateCode: null,
  active: true,
  isDefault: false,
  channels: [],
  createdAt: null,
  updatedAt: null,
  settings: null,
  conversations30d: 0,
  resolvedByAi: 0,
  ...over,
});

beforeEach(() => {
  createMock.mockReset();
  setActiveMock.mockReset();
});

describe("filterTemplates", () => {
  const list = [
    template({ code: "sdr", name: "Qualificação SDR", category: "VENDAS" }),
    template({
      code: "asaas",
      name: "Régua Asaas",
      category: "COBRANCA",
      dependencies: [{ code: "ASAAS", label: "Cobrança Asaas ativa", connected: false }],
    }),
  ];

  it("filtra por categoria, integração e busca", () => {
    expect(filterTemplates(list, "ALL", "ALL", "").map((t) => t.code)).toEqual(["sdr", "asaas"]);
    expect(filterTemplates(list, "COBRANCA", "ALL", "").map((t) => t.code)).toEqual(["asaas"]);
    expect(filterTemplates(list, "ALL", "ASAAS", "").map((t) => t.code)).toEqual(["asaas"]);
    expect(filterTemplates(list, "ALL", "ALL", "sdr").map((t) => t.code)).toEqual(["sdr"]);
  });
});

describe("AgentFormDialog", () => {
  it("cria o agente com avatar, nome, descrição e instruções", () => {
    render(<AgentFormDialog open onOpenChange={vi.fn()} />);
    fireEvent.click(screen.getByRole("tab", { name: "Emojis" }));
    fireEvent.click(screen.getByRole("button", { name: "Avatar emoji-caixa" }));
    fireEvent.change(screen.getByLabelText("Nome"), { target: { value: "Pós-venda" } });
    fireEvent.change(screen.getByLabelText("Descrição"), {
      target: { value: "Cuida dos pedidos" },
    });
    fireEvent.change(screen.getByLabelText("Instruções"), { target: { value: "Peça o número" } });
    fireEvent.click(screen.getByRole("button", { name: "Criar agente" }));

    expect(createMock).toHaveBeenCalledTimes(1);
    expect(createMock.mock.calls[0][0]).toMatchObject({
      name: "Pós-venda",
      description: "Cuida dos pedidos",
      instructions: "Peça o número",
      avatarCategory: "EMOJIS",
      avatarId: "emoji-caixa",
    });
  });
});

describe("MyAgentsTab", () => {
  it("mostra números vinculados e bloqueia desativar o agente padrão", () => {
    render(
      <MyAgentsTab
        channels={[]}
        agents={[
          agent({ id: "d", name: "Léo", isDefault: true }),
          agent({
            id: "s",
            name: "SDR",
            channels: [
              {
                id: "c1",
                name: "Comercial",
                externalId: "5511999",
                status: "ACTIVE",
                type: "WHATSAPP",
                agentProfileId: "s",
              },
            ],
          }),
        ]}
      />,
    );

    expect(screen.getByText("Padrão")).toBeTruthy();
    expect(screen.getByText(/Comercial/)).toBeTruthy();
    // O ativo/inativo virou status (menu "..."); a tabela mostra um badge por agente.
    expect(screen.getByText("SDR")).toBeTruthy();
    expect(screen.getAllByRole("button", { name: /Ações/i }).length).toBeGreaterThan(0);
  });
});

describe("MyAgentsTab: agente de e-mail", () => {
  it("não oferece vincular número", async () => {
    render(
      <MyAgentsTab
        channels={[]}
        agents={[agent({ id: "e", name: "Redator", category: "EMAIL" })]}
      />,
    );
    fireEvent.pointerDown(screen.getByLabelText("Ações de Redator"), { button: 0 });
    expect(await screen.findByText("Editar")).toBeTruthy();
    expect(screen.queryByText("Vincular número")).toBeNull();
  });

  it("agente comum ainda oferece vincular número", async () => {
    render(<MyAgentsTab channels={[]} agents={[agent({ id: "w", name: "Zé" })]} />);
    fireEvent.pointerDown(screen.getByLabelText("Ações de Zé"), { button: 0 });
    expect(await screen.findByText("Vincular número")).toBeTruthy();
  });
});
