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

const { useConversationsMock, canSeeAllMock } = vi.hoisted(() => ({
  useConversationsMock: vi.fn(),
  canSeeAllMock: vi.fn(() => false),
}));

vi.mock("@/features/communication/omnichannel/hooks/useOmnichannel", () => ({
  MESSAGES_PAGE_SIZE: 30,
  useMessageSearch: () => ({ data: undefined, isFetching: false, isError: false }),
  useConversations: (filter: InboxFilter) => useConversationsMock(filter),
  useConversation: () => ({ data: undefined, isLoading: false }),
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
  useConversationAction: () => ({ mutate: vi.fn(), isPending: false }),
  useConversationEvents: () => ({ data: [] }),
  useInboxAgents: () => ({ data: [], isLoading: false, isError: false }),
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

  it("mostra o resumo e os contadores vindos do servidor", () => {
    render(<InboxPage />);

    expect(screen.getByTestId("inbox-summary").textContent).toBe(
      "2 suas · 3 aguardando · 4 com o assistente",
    );
    expect(screen.getByRole("tab", { name: /Em espera/ }).textContent).toBe("Em espera0");
    expect(screen.getByText("Maria Souza")).toBeTruthy();
    expect(lastFilter()).toEqual({ tab: "MINE", q: "", channelType: "WHATSAPP", sort: "RECENT" });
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
