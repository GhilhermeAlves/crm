import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { IntentsTab } from "@/features/automation/agents/components/detail/IntentsTab";
import { AppsTab } from "@/features/automation/agents/components/detail/AppsTab";
import { CallsTab } from "@/features/automation/agents/components/detail/CallsTab";
import { toDraft, sameDraft } from "@/features/automation/agents/components/detail/draft";
import { RESOLVE_TAB } from "@/features/automation/agents/components/detail/AgentDetailPage";
import { parseAgentFile } from "@/features/automation/agents/components/AgentsPage";
import { filterApps } from "@/features/apps/components/AppsCenterPage";
import { APP_CATALOG, APP_GROUPS } from "@/features/apps/catalog";
import type { AgentProfile } from "@/features/automation/agents/types/agents.types";

const { proposeMock } = vi.hoisted(() => ({ proposeMock: vi.fn() }));

vi.mock("@/features/automation/agents/hooks/useAgents", () => ({
  useProposeIntents: () => ({ mutate: proposeMock, isPending: false }),
  useAppCategories: () => ({
    data: [
      {
        code: "PAGAMENTOS",
        label: "Pagamentos",
        description: "Cobranças",
        neverDo: ["Nunca pede CVV ou dados de cartão no chat"],
      },
    ],
  }),
}));

const agent: AgentProfile = {
  id: "a1",
  name: "Léo",
  description: null,
  persona: null,
  objective: null,
  tone: null,
  instructions: "Atenda bem",
  avatarCategory: "ROBOS",
  avatarId: null,
  category: "ATENDIMENTO",
  rulesConversation: [],
  rulesSystem: [],
  rulesVoice: [],
  voiceEnabled: false,
  nextAgentProfileId: null,
  templateCode: null,
  active: false,
  isDefault: false,
  channels: [],
  createdAt: null,
  updatedAt: null,
  settings: null,
  conversations30d: 0,
  resolvedByAi: 0,
};

beforeEach(() => proposeMock.mockReset());

describe("draft", () => {
  it("preenche a configuração padrão quando o agente não tem settings", () => {
    const d = toDraft(agent);
    expect(d.settings.modelName).toBe("gpt-4o-mini");
    expect(d.settings.memoryWindow).toBe(20);
    expect(sameDraft(d, toDraft(agent))).toBe(true);
    expect(sameDraft(d, { ...d, name: "Outro" })).toBe(false);
  });
});

describe("IntentsTab", () => {
  it("propõe intenções e acrescenta ao rascunho sem salvar", () => {
    const onSettings = vi.fn();
    const draft = toDraft(agent);
    proposeMock.mockImplementation((_args, opts) =>
      opts?.onSuccess?.({
        intents: [{ name: "Preço", description: null, examples: [], action: null }],
      }),
    );
    render(<IntentsTab agent={agent} draft={draft} onChange={vi.fn()} onSettings={onSettings} />);
    fireEvent.change(screen.getByPlaceholderText(/Atender dúvidas/), {
      target: { value: "Responder preços" },
    });
    fireEvent.click(screen.getByRole("button", { name: /Propor intenções/ }));

    expect(proposeMock.mock.calls[0][0]).toEqual({ id: "a1", description: "Responder preços" });
    expect(onSettings).toHaveBeenCalledWith({
      intents: [{ name: "Preço", description: null, examples: [], action: null }],
    });
  });

  it("cria intenção vazia com + Nova intenção", () => {
    const onSettings = vi.fn();
    render(
      <IntentsTab
        agent={agent}
        draft={toDraft(agent)}
        onChange={vi.fn()}
        onSettings={onSettings}
      />,
    );
    fireEvent.click(screen.getByRole("button", { name: /Nova intenção/ }));
    expect(onSettings.mock.calls[0][0].intents).toHaveLength(1);
  });
});

describe("AppsTab", () => {
  it("mostra os bloqueios e liga a categoria", () => {
    const onSettings = vi.fn();
    render(
      <AppsTab agent={agent} draft={toDraft(agent)} onChange={vi.fn()} onSettings={onSettings} />,
    );
    expect(screen.getByText("Nunca pede CVV ou dados de cartão no chat")).toBeTruthy();
    fireEvent.click(screen.getByRole("switch", { name: "Usar Pagamentos" }));
    expect(onSettings).toHaveBeenCalledWith({ connectedAppCategories: ["PAGAMENTOS"] });
  });
});

describe("CallsTab", () => {
  it("deixa o atendimento de ligações desligado e marcado como em breve", () => {
    const onSettings = vi.fn();
    render(
      <CallsTab agent={agent} draft={toDraft(agent)} onChange={vi.fn()} onSettings={onSettings} />,
    );
    const toggle = screen.getByRole("switch", { name: "Atender ligações" });
    expect(toggle).toHaveProperty("disabled", true);
    fireEvent.click(toggle);
    expect(onSettings).not.toHaveBeenCalled();
    expect(screen.getByText("Ligações (em breve)")).toBeTruthy();
  });
});

describe("prontidão", () => {
  it("leva cada pendência para a aba certa", () => {
    expect(RESOLVE_TAB.NO_INTENTS).toBe("intencoes");
    expect(RESOLVE_TAB.NO_KNOWLEDGE).toBe("conhecimento");
    expect(RESOLVE_TAB.EMPTY_INSTRUCTIONS).toBe("persona");
  });
});

describe("parseAgentFile", () => {
  it("aceita só sender.agent versão 1", () => {
    const ok = { format: "sender.agent", version: 1, agent: { name: "X" } };
    expect(parseAgentFile(JSON.stringify(ok))?.agent.name).toBe("X");
    expect(parseAgentFile(JSON.stringify({ ...ok, version: 2 }))).toBeNull();
    expect(parseAgentFile("não é json")).toBeNull();
  });
});

describe("Central de Apps", () => {
  it("todo app pertence a um grupo conhecido", () => {
    APP_CATALOG.forEach((a) => expect(APP_GROUPS).toContain(a.group));
  });

  it("filtra por categoria e busca", () => {
    expect(filterApps(APP_CATALOG, "Telefonia", "").every((a) => a.group === "Telefonia")).toBe(
      true,
    );
    expect(filterApps(APP_CATALOG, "ALL", "asaas").map((a) => a.code)).toEqual(["asaas"]);
  });
});
