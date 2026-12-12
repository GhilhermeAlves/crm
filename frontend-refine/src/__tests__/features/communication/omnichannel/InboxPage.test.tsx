import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { render, screen, fireEvent, within, act } from "@testing-library/react";
import type {
  Conversation,
  InboxFilter,
} from "@/features/communication/omnichannel/types/omnichannel.types";

if (!Element.prototype.scrollIntoView) {
  Element.prototype.scrollIntoView = vi.fn();
}

function conv(id: string, over: Partial<Conversation> = {}): Conversation {
  return {
    id,
    channelId: "ch-wa",
    contactId: null,
    externalPhone: `55119999900${id}`,
    status: "OPEN",
    mode: "HUMAN",
    lastMessageAt: "2026-12-09T12:00:00Z",
    lastMessage: `mensagem ${id}`,
    unreadCount: 0,
    createdAt: "2026-12-09T11:00:00Z",
    contactName: null,
    contactAvatarUrl: null,
    channelName: "suporte",
    queueId: null,
    queueName: null,
    assigneeId: "me",
    assigneeName: "Eu",
    waitingSince: null,
    firstResponseAt: null,
    snoozedUntil: null,
    isGroup: false,
    ...over,
  };
}

const { useConversationsMock, canSeeAllMock, bulkMutateMock, hitMock, useConversationMock } =
  vi.hoisted(() => ({
    bulkMutateMock: vi.fn(),
    hitMock: vi.fn(),
    useConversationMock: vi.fn((_id: string | null, _count: number) => ({
      data: undefined,
      isLoading: false,
    })),
    useConversationsMock: vi.fn(),
    canSeeAllMock: vi.fn(() => false),
  }));

vi.mock("@/features/communication/omnichannel/hooks/useMonitor", () => ({
  usePresence: () => ({}),
  useSetPaused: () => ({ mutate: vi.fn(), isPending: false }),
}));
vi.mock("@/features/communication/omnichannel/hooks/useFlows", () => ({
  useFlows: () => ({ data: [], isLoading: false }),
  useChangeFlow: () => ({ mutate: vi.fn(), isPending: false }),
  useConversationFlow: () => ({ data: null }),
  useStartFlow: () => ({ mutate: vi.fn(), isPending: false }),
  useStopFlow: () => ({ mutate: vi.fn(), isPending: false }),
}));
vi.mock("@/features/communication/omnichannel/hooks/useOmnichannel", () => ({
  MESSAGES_PAGE_SIZE: 30,
  useMessageSearch: () => ({ data: undefined, isFetching: false, isError: false }),
  useConversations: (filter: InboxFilter) => useConversationsMock(filter),
  useConversation: (id: string | null, count: number) => useConversationMock(id, count),
  useChannels: () => ({
    data: [
      { id: "ch-wa", type: "WHATSAPP", name: "suporte" },
      { id: "ch-ig", type: "INSTAGRAM", name: "insta" },
    ],
  }),
  useAddIgnoredContact: () => ({ mutate: vi.fn(), isPending: false }),
  useMarkRead: () => ({ mutate: vi.fn() }),
  useSendMessage: () => ({ mutate: vi.fn(), isPending: false }),
  useOmnichannelPermissions: () => ({
    canSend: true,
    canUpdate: true,
    canTakeover: true,
    canSeeAll: canSeeAllMock(),
    canFollowUpRead: false,
    canFollowUpManage: false,
  }),
  useTakeoverConversation: () => ({ mutate: vi.fn(), isPending: false }),
  useReleaseConversation: () => ({ mutate: vi.fn(), isPending: false }),
  useRetryMessage: () => ({ mutate: vi.fn(), isPending: false }),
  useSendMedia: () => ({ mutate: vi.fn(), isPending: false }),
  useConversationAction: () => ({ mutate: vi.fn(), isPending: false }),
  useBulkAction: () => ({ mutate: bulkMutateMock, isPending: false }),
  useSearchAllMessages: () => ({
    data: { content: [hitMock()], totalElements: 1 },
    isLoading: false,
    isError: false,
  }),
  useConversationNotes: () => ({ data: [] }),
  useChangeNote: () => ({ mutate: vi.fn(), isPending: false }),
  useQuickReplies: () => ({ data: [] }),
  useScheduledMessages: () => ({ data: [] }),
  useChangeScheduled: () => ({ mutate: vi.fn(), isPending: false }),
  useConversationEvents: () => ({ data: [] }),
  useInboxAgents: () => ({
    data: [{ id: "u-2", name: "Bruno" }],
    isLoading: false,
    isError: false,
  }),
  usePinConversation: () => ({ mutate: vi.fn(), isPending: false }),
  useAcceptConversation: () => ({ mutate: vi.fn(), isPending: false }),
  useCloseReasons: () => ({ data: [{ id: "r-1", name: "Venda realizada" }] }),
  useResolveConversation: () => ({ mutate: vi.fn(), isPending: false }),
  useSnoozeConversation: () => ({ mutate: vi.fn(), isPending: false }),
  useMoveToQueue: () => ({ mutate: vi.fn(), isPending: false }),
  useQueues: () => ({ data: [{ id: "q-1", name: "Comercial", openConversations: 1 }] }),
  useConversationFollowUps: () => ({ data: undefined }),
  useCreateFollowUp: () => ({ mutate: vi.fn(), isPending: false }),
  useCancelFollowUp: () => ({ mutate: vi.fn(), isPending: false }),
  useNow: () => new Date("2026-12-09T12:10:00Z"),
}));

vi.mock("@/features/communication/omnichannel/hooks/useInboxRealtime", () => ({
  useInboxRealtime: vi.fn(),
}));
vi.mock("@/features/identity/auth/hooks/useAuthorization", () => ({
  useAuthorization: () => ({ can: () => true }),
}));
vi.mock("@/features/masterdata/contacts/hooks/useContacts", () => ({
  useContactTags: () => ({ data: [{ id: "g-1", name: "VIP", color: "#000" }] }),
}));
vi.mock("@/features/identity/auth/hooks/useAuth", () => ({ useAuth: () => ({ user: null }) }));

vi.mock("@/features/automation/ai/hooks/useAi", () => ({
  useSuggestReply: () => ({ mutate: vi.fn(), isPending: false }),
  useAiPermissions: () => ({ canSuggest: false }),
}));

import InboxPage from "@/app/(dashboard)/inbox/page";

const lastFilter = (): InboxFilter => useConversationsMock.mock.calls.at(-1)?.[0];

describe("Inbox (layout ClickMassa, servidor)", () => {
  beforeEach(() => {
    useConversationsMock.mockReset();
    canSeeAllMock.mockReturnValue(false);
    useConversationsMock.mockReturnValue({
      data: {
        content: [conv("01", { contactName: "Maria Souza" }), conv("02")],
        page: 0,
        pageSize: 50,
        totalElements: 2,
        totalPages: 1,
        counts: { MINE: 2, PENDING: 3, AI: 4, RESOLVED: 1 },
      },
    });
  });

  afterEach(() => vi.useRealTimers());

  it("abre a conversa pedida no endereço, no canal dela", () => {
    localStorage.setItem("inbox:contact-panel", "false");
    window.history.replaceState(null, "", "/inbox?conversation=07");
    const detail = {
      ...conv("07", { channelId: "ch-ig", contactName: "Paula" }),
      messages: { content: [], page: 0, pageSize: 30, totalElements: 0, totalPages: 0 },
    };
    useConversationMock.mockImplementation((id) => ({
      data: (id === "07" ? detail : undefined) as undefined,
      isLoading: false,
    }));
    render(<InboxPage />);
    expect(screen.getAllByText("Paula").length).toBeGreaterThan(0);
    expect(lastFilter().channelType).toBe("INSTAGRAM");
    expect(window.location.search).toBe("");
    useConversationMock.mockImplementation(() => ({ data: undefined, isLoading: false }));
    localStorage.clear();
  });

  it("filtra pela etiqueta do cliente", () => {
    render(<InboxPage />);
    fireEvent.click(screen.getByRole("button", { name: "Filtrar" }));
    fireEvent.change(screen.getByLabelText("Etiqueta do cliente"), { target: { value: "g-1" } });
    expect(lastFilter().tagId).toBe("g-1");
  });

  it("mostra o resumo e os contadores vindos do servidor", () => {
    render(<InboxPage />);

    expect(screen.getByTestId("inbox-summary").textContent).toBe(
      "2 suas · 3 aguardando · 4 com o Léo",
    );
    expect(screen.getByRole("tab", { name: /Em espera/ }).textContent).toBe("Espera0");
    expect(screen.getByText("Maria Souza")).toBeTruthy();
    expect(lastFilter()).toEqual({ tab: "MINE", q: "", channelType: "WHATSAPP", sort: "RECENT" });
  });

  it("combina filtros e limpa todos", () => {
    render(<InboxPage />);
    fireEvent.click(screen.getByRole("button", { name: "Filtrar" }));
    fireEvent.change(screen.getByLabelText("Responsável"), { target: { value: "u-2" } });
    fireEvent.change(screen.getByLabelText("Tipo de conversa"), { target: { value: "false" } });
    fireEvent.click(screen.getByLabelText("Só não lidas"));
    expect(lastFilter()).toMatchObject({ assigneeId: "u-2", group: false, unreadOnly: true });

    fireEvent.click(screen.getByRole("button", { name: "Limpar filtros" }));
    expect(lastFilter()).toEqual({ tab: "MINE", q: "", channelType: "WHATSAPP", sort: "RECENT" });
  });

  it("aplica a ação nas marcadas e mantém marcada só a que falhou", () => {
    render(<InboxPage />);
    fireEvent.click(screen.getByRole("button", { name: "Selecionar conversas" }));
    fireEvent.click(screen.getByRole("button", { name: "Selecionar todas" }));
    fireEvent.change(screen.getByLabelText("Ação para as selecionadas"), {
      target: { value: "ASSIGN:u-2" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Aplicar" }));

    const [request, options] = bulkMutateMock.mock.lastCall!;
    expect(request).toEqual({ conversationIds: ["01", "02"], action: "ASSIGN", userId: "u-2" });
    act(() => options.onSuccess({ succeeded: ["01"], failed: [{ conversationId: "02" }] }));
    expect(screen.getByText("1 selecionada(s)")).toBeTruthy();
  });

  it("abre a conversa carregando até a mensagem encontrada", () => {
    hitMock.mockReturnValue({
      messageId: "m-9",
      body: "segue o laudo",
      direction: "INBOUND",
      createdAt: "2026-12-09T12:00:00Z",
      position: 45,
      conversation: conv("07"),
    });
    vi.useFakeTimers();
    render(<InboxPage />);
    fireEvent.click(screen.getByRole("button", { name: "Buscar nas mensagens" }));
    fireEvent.change(screen.getByLabelText("Buscar nas mensagens"), { target: { value: "laudo" } });
    act(() => vi.advanceTimersByTime(500));
    fireEvent.click(screen.getByRole("button", { name: /segue o laudo/ }));

    expect(useConversationMock.mock.lastCall).toEqual(["07", 60]);
  });

  it("pede ao servidor a aba escolhida", () => {
    render(<InboxPage />);

    fireEvent.mouseDown(screen.getByRole("tab", { name: /Aguardando/ }));
    expect(lastFilter().tab).toBe("PENDING");

    fireEvent.mouseDown(screen.getByRole("tab", { name: /Finalizadas/ }));
    expect(lastFilter().tab).toBe("RESOLVED");
  });

  it("busca no servidor depois de parar de digitar", () => {
    vi.useFakeTimers();
    render(<InboxPage />);

    fireEvent.change(screen.getByLabelText("Buscar cliente por nome ou telefone"), {
      target: { value: "maria" },
    });
    expect(lastFilter().q).toBe("");

    act(() => {
      vi.advanceTimersByTime(300);
    });
    expect(lastFilter().q).toBe("maria");
  });

  it("troca o canal e a ordenação", () => {
    render(<InboxPage />);

    fireEvent.click(
      within(screen.getByRole("group", { name: "Canal" })).getByRole("button", {
        name: "Instagram",
      }),
    );
    expect(lastFilter().channelType).toBe("INSTAGRAM");

    fireEvent.click(screen.getByRole("button", { name: "Mais novas primeiro" }));
    expect(lastFilter().sort).toBe("OLDEST");
  });

  it("filtra por fila no servidor", () => {
    render(<InboxPage />);

    fireEvent.change(screen.getByLabelText("Filtrar por setor"), { target: { value: "q-1" } });
    expect(lastFilter().queueId).toBe("q-1");

    fireEvent.change(screen.getByLabelText("Filtrar por setor"), { target: { value: "" } });
    expect(lastFilter().queueId).toBeUndefined();
  });

  it("mostra a aba Todos só para quem gerencia o Inbox", () => {
    const { unmount } = render(<InboxPage />);
    expect(screen.queryByRole("tab", { name: /Todas/ })).toBeNull();
    unmount();

    canSeeAllMock.mockReturnValue(true);
    render(<InboxPage />);
    fireEvent.mouseDown(screen.getByRole("tab", { name: /Todas/ }));
    expect(lastFilter().tab).toBe("ALL");
  });

  it("mostra o estado vazio da aba", () => {
    useConversationsMock.mockReturnValue({
      data: { content: [], page: 0, pageSize: 50, totalElements: 0, totalPages: 0, counts: {} },
    });
    render(<InboxPage />);

    expect(screen.getByText("Tudo limpo por aqui")).toBeTruthy();
    expect(screen.getByText("Nenhuma conversa sua. Aceite uma em Aguardando.")).toBeTruthy();
  });
});
