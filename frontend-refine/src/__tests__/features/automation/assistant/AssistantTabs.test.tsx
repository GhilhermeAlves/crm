import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { AssistantGrowthTab } from "@/features/automation/assistant/components/AssistantGrowthTab";
import { AssistantReportTab } from "@/features/automation/assistant/components/AssistantReportTab";
import { AssistantShell } from "@/features/automation/assistant/components/AssistantShell";
import { AssistantTodayTab } from "@/features/automation/assistant/components/AssistantTodayTab";
import { cost, dateRange, longDate } from "@/features/automation/assistant/lib/format";
import type {
  AssistantHistory,
  AssistantReport,
  AssistantToday,
} from "@/features/automation/assistant/types/assistant.types";

const { api, push, pathname } = vi.hoisted(() => ({
  api: {
    today: vi.fn(),
    growth: vi.fn(),
    report: vi.fn(),
    questions: vi.fn(),
    history: vi.fn(),
    dismiss: vi.fn(),
    authorize: vi.fn(),
    decide: vi.fn(),
  },
  push: vi.fn(),
  pathname: vi.fn(() => "/assistente/hoje"),
}));

const loaded = (data: unknown) => ({ data, isLoading: false, isError: false, refetch: vi.fn() });

vi.mock("next/navigation", () => ({
  usePathname: () => pathname(),
  useRouter: () => ({ push }),
}));
vi.mock("@/features/identity/auth/hooks/useAuth", () => ({
  useAuth: () => ({ user: { id: "u-1", companyId: "c-1" } }),
}));
vi.mock("@/features/automation/ai/hooks/useAi", () => ({
  useAiPermissions: () => ({ canChat: true, canManageAgentConfig: true }),
  useAiWallet: () => ({ data: { todayUserSpentBrl: 1.5 } }),
}));
vi.mock("@/features/automation/assistant/hooks/useAssistant", () => ({
  useAssistantToday: () => loaded(api.today()),
  useAssistantGrowth: () => loaded(api.growth()),
  useAssistantReport: (period: string, back: number) => loaded(api.report(period, back)),
  useAskedQuestions: (filter: string) => loaded(api.questions(filter)),
  useAssistantHistory: () => loaded(api.history()),
  useDismissItem: () => ({ mutate: api.dismiss, isPending: false }),
  useAuthorizeHistory: () => ({ mutate: api.authorize, isPending: false }),
  useDecideSuggestion: () => ({ mutate: api.decide, isPending: false }),
}));

const today: AssistantToday = {
  date: "2026-12-16",
  steps: [
    {
      key: "WHATSAPP",
      label: "Conectar o seu WhatsApp",
      route: "/connections/channels",
      done: false,
    },
    { key: "TEAM", label: "Convidar a sua equipe", route: "/members", done: true },
  ],
  cards: [
    {
      key: "WAITING_QUEUE",
      title: "3 clientes esperando resposta",
      description: "A espera mais antiga é de 2 horas.",
      actionLabel: "Abrir a conversa",
      actionRoute: "/inbox?conversation=c-9",
      question: "Quem espera?",
    },
  ],
  changes: [
    { key: "CHANGE_TICKETS", text: "Atendimentos subiram 20%", percent: 20, improved: true },
  ],
};

const report: AssistantReport = {
  from: "2026-12-10",
  to: "2026-12-16",
  latest: true,
  answered: { current: 12, previous: 10, percent: 20 },
  resumedDeals: 2,
  agent: { conversations: 7, resolved: 4, handedOff: 3 },
  taughtAnswers: 1,
  actions: { tasks: 5, scheduled: 1, rescheduled: 0 },
  deals: [
    { pipeline: "Vendas", stage: "Novo", open: 2, openValue: 100, stale: 1, staleValue: 40 },
    { pipeline: "Vendas", stage: "Proposta", open: 1, openValue: 50, stale: 0, staleValue: 0 },
  ],
  openQuestions: [],
};

const history: AssistantHistory = {
  conversations: 4,
  sampleDays: 90,
  estimatedCostBrl: 0.0123,
  creditBrl: null,
  enoughCredit: true,
  consents: [],
  suggestions: [{ id: "s-1", question: "Que horas abre?", answer: "Às 8h" }],
};

beforeEach(() => {
  vi.clearAllMocks();
  pathname.mockReturnValue("/assistente/hoje");
  api.today.mockReturnValue(today);
  api.growth.mockReturnValue([]);
  api.report.mockReturnValue(report);
  api.questions.mockReturnValue([]);
  api.history.mockReturnValue(history);
});

describe("AssistantShell", () => {
  it("mostra abas, pendências de hoje e gasto do dia", () => {
    render(<AssistantShell>conteúdo</AssistantShell>);
    expect(screen.getByRole("link", { name: /Hoje/ }).getAttribute("aria-current")).toBe("page");
    expect(screen.getByRole("link", { name: /Hoje/ }).textContent).toBe("Hoje1");
    expect(screen.getByText("R$ 1,50")).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: "Nova conversa" }));
    expect(push).toHaveBeenCalledWith("/assistente");
  });

  it("conversa aberta pelo endereço deixa a aba Conversa ativa", () => {
    pathname.mockReturnValue("/assistente/conv-1");
    render(<AssistantShell>conteúdo</AssistantShell>);
    expect(screen.getByRole("link", { name: "Conversa" }).getAttribute("aria-current")).toBe(
      "page",
    );
  });
});

describe("AssistantTodayTab", () => {
  it("mostra próximo passo, cartão e mudanças, e esconde do jeito pedido", () => {
    render(<AssistantTodayTab />);
    expect(screen.getByText("quarta-feira, 16 de dezembro")).toBeTruthy();
    expect(screen.getByText("Conectar o seu WhatsApp")).toBeTruthy();
    expect(screen.getByText("melhorou")).toBeTruthy();
    expect(screen.getByRole("link", { name: "Perguntar ao assistente" }).getAttribute("href")).toBe(
      "/assistente?pergunta=Quem%20espera%3F",
    );

    fireEvent.click(screen.getByText("Agora não"));
    fireEvent.click(screen.getByText("Não sugerir isso"));
    fireEvent.click(screen.getByText("Dispensar"));
    expect(api.dismiss.mock.calls.map((call) => call[0])).toEqual([
      { key: "WAITING_QUEUE", kind: "SNOOZE" },
      { key: "WAITING_QUEUE", kind: "MUTE" },
      { key: "CHANGE_TICKETS", kind: "DISMISS" },
    ]);

    fireEvent.click(screen.getByText("Ver todos os passos"));
    expect(screen.getByText("Convidar a sua equipe")).toBeTruthy();
  });
});

describe("AssistantGrowthTab", () => {
  it("sem sugestões mostra o estado vazio", () => {
    render(<AssistantGrowthTab />);
    expect(screen.getByText("Nenhuma sugestão para a sua conta agora.")).toBeTruthy();
  });
});

describe("AssistantReportTab", () => {
  it("mostra os blocos, soma os negócios e navega entre períodos", () => {
    render(<AssistantReportTab />);
    expect(screen.getByText("Resultado da semana")).toBeTruthy();
    expect(screen.getByText("+20% vs. período anterior")).toBeTruthy();
    expect(screen.getByText("O CRM ainda não tem cadastro de metas.")).toBeTruthy();
    expect(screen.getByText("Total").closest("tr")?.textContent).toBe(
      "Total3 (R$ 150,00)1 (R$ 40,00)",
    );
    expect((screen.getByLabelText("Próximo período") as HTMLButtonElement).disabled).toBe(true);

    fireEvent.click(screen.getByLabelText("Período anterior"));
    expect(api.report).toHaveBeenLastCalledWith("WEEK", 1);
    fireEvent.click(screen.getByRole("button", { name: "Mês" }));
    expect(api.report).toHaveBeenLastCalledWith("MONTH", 0);
  });

  it("bloco sem permissão não aparece como zero", () => {
    api.report.mockReturnValue({ ...report, answered: null, deals: null, openQuestions: null });
    render(<AssistantReportTab />);
    expect(screen.queryByRole("link", { name: "Ver relatório de atendimento" })).toBeNull();
    expect(screen.queryByText("Negócios em aberto e parados")).toBeNull();
    expect(screen.queryByText(/Perguntas sem resposta/)).toBeNull();
  });

  it("filtra as próprias perguntas", () => {
    render(<AssistantReportTab />);
    fireEvent.click(screen.getByRole("button", { name: "O que eu não soube" }));
    expect(api.questions).toHaveBeenLastCalledWith("UNANSWERED");
  });

  it("sem crédito não deixa autorizar; sugestão editada vai na aprovação", () => {
    api.history.mockReturnValue({ ...history, creditBrl: 0, enoughCredit: false });
    render(<AssistantReportTab />);
    const authorize = screen.getByRole("button", { name: "Autorizar a leitura" });
    expect((authorize as HTMLButtonElement).disabled).toBe(true);

    fireEvent.change(screen.getByLabelText("Resposta para: Que horas abre?"), {
      target: { value: "Às 8h30" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Aprovar" }));
    expect(api.decide).toHaveBeenCalledWith({ id: "s-1", approve: true, answer: "Às 8h30" });
  });
});

describe("formatos", () => {
  it("datas e custo em português", () => {
    const now = new Date(2026, 11, 16);
    expect(dateRange("2026-12-10", "2026-12-16", now)).toBe("10 a 16 de dezembro");
    expect(dateRange("2026-11-28", "2026-12-04", now)).toBe("28 de novembro a 4 de dezembro");
    expect(dateRange("2025-12-01", "2025-12-31", now)).toBe("1 a 31 de dezembro de 2025");
    expect(longDate("2026-12-16")).toBe("quarta-feira, 16 de dezembro");
    expect(cost(0.0787)).toBe("R$ 0,0787");
  });
});
