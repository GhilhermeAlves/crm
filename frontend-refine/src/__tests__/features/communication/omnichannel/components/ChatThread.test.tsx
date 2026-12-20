import { describe, it, expect, vi, beforeEach } from "vitest";
import { act, render, screen, fireEvent, within } from "@testing-library/react";
import { ChatThread } from "@/features/communication/omnichannel/components/ChatThread";
import { toServerDateTime } from "@/features/communication/omnichannel/utils/messageDates";
import type { ConversationDetail } from "@/features/communication/omnichannel/types/omnichannel.types";

if (!Element.prototype.scrollIntoView) {
  Element.prototype.scrollIntoView = vi.fn();
}

const {
  canSuggestMock,
  canTakeoverMock,
  canFollowUpReadMock,
  canFollowUpManageMock,
  suggestMutateMock,
  takeoverMutateMock,
  releaseMutateMock,
  followUpsDataMock,
  createFollowUpMutateMock,
  cancelFollowUpMutateMock,
  acceptMutateMock,
  resolveMutateMock,
  moveQueueMutateMock,
  snoozeMutateMock,
  searchMock,
  retryMutateMock,
  actionMutateMock,
  eventsMock,
  notesMock,
  changeNoteMutateMock,
  scheduleMutateMock,
} = vi.hoisted(() => ({
  moveQueueMutateMock: vi.fn(),
  snoozeMutateMock: vi.fn(),
  searchMock: vi.fn(),
  retryMutateMock: vi.fn(),
  actionMutateMock: vi.fn(),
  eventsMock: vi.fn((): unknown[] => []),
  notesMock: vi.fn((): unknown[] => []),
  changeNoteMutateMock: vi.fn(),
  scheduleMutateMock: vi.fn(),
  acceptMutateMock: vi.fn(),
  resolveMutateMock: vi.fn(),
  canSuggestMock: vi.fn(() => true),
  canTakeoverMock: vi.fn(() => true),
  canFollowUpReadMock: vi.fn(() => true),
  canFollowUpManageMock: vi.fn(() => true),
  suggestMutateMock: vi.fn(),
  takeoverMutateMock: vi.fn(),
  releaseMutateMock: vi.fn(),
  followUpsDataMock: vi.fn(),
  createFollowUpMutateMock: vi.fn(),
  cancelFollowUpMutateMock: vi.fn(),
}));

const sendMediaMutateMock = vi.hoisted(() => vi.fn());
vi.mock("@/features/automation/ai/hooks/useAi", () => ({
  useSuggestReply: () => ({ mutate: suggestMutateMock, isPending: false }),
  useAiPermissions: () => ({ canSuggest: canSuggestMock() }),
}));

vi.mock("@/features/communication/omnichannel/hooks/useFlows", () => ({
  useFlows: () => ({ data: [], isLoading: false }),
  useChangeFlow: () => ({ mutate: vi.fn(), isPending: false }),
  useConversationFlow: () => ({ data: null }),
  useStartFlow: () => ({ mutate: vi.fn(), isPending: false }),
  useStopFlow: () => ({ mutate: vi.fn(), isPending: false }),
}));
vi.mock("@/features/communication/omnichannel/hooks/useOmnichannel", () => ({
  useOmnichannelPermissions: () => ({
    canRead: true,
    canSend: true,
    canCreate: true,
    canUpdate: true,
    canDelete: true,
    canTakeover: canTakeoverMock(),
    canFollowUpRead: canFollowUpReadMock(),
    canFollowUpManage: canFollowUpManageMock(),
  }),
  useTakeoverConversation: () => ({ mutate: takeoverMutateMock, isPending: false }),
  useReleaseConversation: () => ({ mutate: releaseMutateMock, isPending: false }),
  useConversationFollowUps: () => ({ data: followUpsDataMock() }),
  useCreateFollowUp: () => ({ mutate: createFollowUpMutateMock, isPending: false }),
  useCancelFollowUp: () => ({ mutate: cancelFollowUpMutateMock, isPending: false }),
  useRetryMessage: () => ({ mutate: retryMutateMock, isPending: false }),
  useSendMedia: () => ({ mutate: sendMediaMutateMock, isPending: false }),
  useConversationAction: () => ({ mutate: actionMutateMock, isPending: false }),
  useConversationNotes: () => ({ data: notesMock() }),
  useChangeNote: () => ({ mutate: changeNoteMutateMock, isPending: false }),
  useNow: () => new Date(),
  useScheduledMessages: () => ({ data: [] }),
  useChangeScheduled: () => ({ mutate: scheduleMutateMock, isPending: false }),
  useQuickReplies: () => ({
    data: [
      { id: "qr-1", shortcut: "endereco", body: "Olá {{nome}}, ficamos na Rua A." },
      { id: "qr-2", shortcut: "pix", body: "Nossa chave Pix" },
    ],
  }),
  useConversationEvents: () => ({ data: eventsMock() }),
  useInboxAgents: () => ({
    data: [
      { id: "user-1", name: "Ana Lima" },
      { id: "user-2", name: "João Souza" },
    ],
    isLoading: false,
    isError: false,
  }),
  useAcceptConversation: () => ({ mutate: acceptMutateMock, isPending: false }),
  useCloseReasons: () => ({ data: [{ id: "r-1", name: "Venda realizada" }] }),
  useResolveConversation: () => ({ mutate: resolveMutateMock, isPending: false }),
  useMessageSearch: (id: string, q: string) => searchMock(id, q),
  useSnoozeConversation: () => ({ mutate: snoozeMutateMock, isPending: false }),
  useMoveToQueue: () => ({ mutate: moveQueueMutateMock, isPending: false }),
  useQueues: () => ({
    data: [
      { id: "q-1", name: "Comercial", openConversations: 2 },
      { id: "q-2", name: "Suporte", openConversations: 0 },
    ],
  }),
}));

function detail(
  mode: ConversationDetail["mode"],
  over: Partial<ConversationDetail> = {},
): ConversationDetail {
  return {
    createdAt: "2026-09-05T09:55:00",
    contactName: null,
    contactAvatarUrl: null,
    channelName: null,
    queueId: null,
    queueName: null,
    assigneeId: "user-1",
    assigneeName: "Ana Lima",
    waitingSince: null,
    firstResponseAt: null,
    snoozedUntil: null,
    isGroup: false,
    id: "conv-1",
    channelId: "ch-1",
    contactId: "ct-1",
    externalPhone: "+5511999998888",
    status: "OPEN",
    mode,
    lastMessageAt: "2026-09-05T10:00:00",
    unreadCount: 0,
    messages: {
      content: [
        {
          id: "m-1",
          conversationId: "conv-1",
          direction: "INBOUND",
          senderPhone: "+5511999998888",
          recipientPhone: null,
          type: "TEXT",
          body: "Qual o horário de atendimento?",
          status: "SENT",
          externalMessageId: "wamid-1",
          providerError: null,
          sentAt: "2026-09-05T10:00:00",
          createdAt: "2026-09-05T10:00:00",
          origin: "CONTACT",
          senderName: null,
        },
      ],
      page: 0,
      pageSize: 30,
      totalElements: 1,
      totalPages: 1,
    },
    ...over,
  };
}

/** As ações menos usadas ficam no menu Opções. */
function option(name: RegExp | string) {
  if (!screen.queryByRole("menu")) {
    fireEvent.keyDown(screen.getByRole("button", { name: "Opções" }), { key: "Enter" });
  }
  return screen.queryByRole("menuitem", { name });
}

describe("ChatThread (Sprint 3 - Human Takeover / Sprint 4 - Follow-ups)", () => {
  beforeEach(() => {
    canSuggestMock.mockReset();
    canTakeoverMock.mockReset();
    canFollowUpReadMock.mockReset();
    canFollowUpManageMock.mockReset();
    suggestMutateMock.mockReset();
    takeoverMutateMock.mockReset();
    releaseMutateMock.mockReset();
    followUpsDataMock.mockReset();
    createFollowUpMutateMock.mockReset();
    cancelFollowUpMutateMock.mockReset();
    canSuggestMock.mockReturnValue(true);
    canTakeoverMock.mockReturnValue(true);
    canFollowUpReadMock.mockReturnValue(true);
    canFollowUpManageMock.mockReturnValue(true);
    followUpsDataMock.mockReturnValue(undefined);
  });

  it("mostra estado vazio quando nenhuma conversa é selecionada", () => {
    render(
      <ChatThread
        detail={undefined}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
      />,
    );
    expect(screen.getByText("Selecione uma conversa")).toBeTruthy();
  });

  it("mostra botão Assumir manualmente em modo AUTOMATIC e chama takeover", () => {
    render(
      <ChatThread
        detail={detail("AUTOMATIC")}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
      />,
    );

    const button = screen.getByRole("button", { name: /Assumir manualmente/i });
    fireEvent.click(button);

    expect(takeoverMutateMock).toHaveBeenCalledWith("conv-1");
    expect(releaseMutateMock).not.toHaveBeenCalled();
    expect(screen.queryByText("Atendimento humano")).toBeNull();
  });

  it("mostra badge de atendimento humano e botão Devolver ao assistente em modo HUMAN", () => {
    render(
      <ChatThread
        detail={detail("HUMAN")}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
      />,
    );

    const button = option(/Devolver para IA/i)!;
    fireEvent.click(button);

    expect(releaseMutateMock).toHaveBeenCalledWith("conv-1");
    expect(takeoverMutateMock).not.toHaveBeenCalled();
  });

  it("não mostra o botão de takeover sem a permissão omnichannel:takeover", () => {
    canTakeoverMock.mockReturnValue(false);
    render(
      <ChatThread
        detail={detail("AUTOMATIC")}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
      />,
    );

    expect(screen.queryByRole("button", { name: /Assumir manualmente/i })).toBeNull();
  });

  it("mostra Ignorar contato no topo quando há onIgnore", () => {
    const onIgnore = vi.fn();
    render(
      <ChatThread
        detail={detail("AUTOMATIC")}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
        onIgnore={onIgnore}
      />,
    );

    fireEvent.click(option(/Ignorar contato/i)!);

    expect(onIgnore).toHaveBeenCalled();
  });

  it("reinicia o assistente só depois de confirmar", () => {
    actionMutateMock.mockClear();
    render(
      <ChatThread
        detail={detail("AUTOMATIC")}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
      />,
    );

    fireEvent.click(option(/Reiniciar IA/)!);
    expect(actionMutateMock).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole("button", { name: "Reiniciar IA" }));

    expect(actionMutateMock.mock.lastCall?.[0]).toEqual({
      conversationId: detail("AUTOMATIC").id,
      action: { type: "restart-ai" },
    });
  });
});

describe("ChatThread (layout ClickMassa - cabeçalho)", () => {
  beforeEach(() => {
    canTakeoverMock.mockReturnValue(true);
    canFollowUpReadMock.mockReturnValue(true);
    canFollowUpManageMock.mockReturnValue(true);
    followUpsDataMock.mockReturnValue(undefined);
  });

  it("mostra iniciais, telefone, canal e o modo Com a IA", () => {
    render(
      <ChatThread
        detail={detail("AUTOMATIC")}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
        channelName="suporte"
      />,
    );

    expect(screen.getByText("+5511999998888")).toBeTruthy();
    expect(screen.getByText("suporte · Cliente vinculado")).toBeTruthy();
    expect(screen.getByText("IA")).toBeTruthy();
    expect(screen.getByText("88")).toBeTruthy();
  });

  it("usa o nome do contato no título e o telefone embaixo", () => {
    render(
      <ChatThread
        detail={{ ...detail("HUMAN"), contactName: "Maria Souza" }}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
        channelName="suporte"
      />,
    );

    expect(screen.getByText("Maria Souza")).toBeTruthy();
    expect(screen.getByText("MS")).toBeTruthy();
    expect(screen.getByText("suporte · +5511999998888 · Cliente vinculado")).toBeTruthy();
  });

  it("volta para a lista pelo botão do celular", () => {
    const onBack = vi.fn();
    render(
      <ChatThread
        detail={detail("AUTOMATIC")}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
        onBack={onBack}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: "Voltar para a lista" }));
    expect(onBack).toHaveBeenCalled();
  });

  it("avisa do canal removido e leva aos canais", () => {
    render(
      <ChatThread
        detail={detail("HUMAN")}
        isLoading={false}
        canSend={false}
        channelProblem="removed"
        onSend={vi.fn()}
        sending={false}
      />,
    );

    expect(screen.getByRole("status").textContent).toContain("canal desta conversa foi removido");
    expect(screen.getByRole("link", { name: "Ver canais" }).getAttribute("href")).toBe(
      "/connections/channels",
    );
  });

  it("mantém a sugestão de resposta com IA no campo", () => {
    suggestMutateMock.mockImplementation((_id, opts) =>
      opts.onSuccess({ suggestion: "Atendemos das 8h às 18h." }),
    );
    canSuggestMock.mockReturnValue(true);
    render(
      <ChatThread
        detail={detail("HUMAN")}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: "Sugerir resposta com o assistente" }));
    expect((screen.getByPlaceholderText("Escreva sua mensagem…") as HTMLInputElement).value).toBe(
      "Atendemos das 8h às 18h.",
    );
  });
});

describe("ChatThread (Sprint 4 - Follow-ups)", () => {
  beforeEach(() => {
    canFollowUpReadMock.mockReset();
    canFollowUpManageMock.mockReset();
    followUpsDataMock.mockReset();
    createFollowUpMutateMock.mockReset();
    cancelFollowUpMutateMock.mockReset();
    canFollowUpReadMock.mockReturnValue(true);
    canFollowUpManageMock.mockReturnValue(true);
    followUpsDataMock.mockReturnValue(undefined);
  });

  it("sem follow-up agendado não ocupa espaço na conversa", () => {
    render(
      <ChatThread
        detail={detail("AUTOMATIC")}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
      />,
    );

    expect(screen.queryByText("Próximo follow-up")).toBeNull();
  });

  it("mostra o próximo follow-up pendente e permite cancelar", () => {
    followUpsDataMock.mockReturnValue({
      content: [
        {
          id: "fu-1",
          conversationId: "conv-1",
          status: "PENDING",
          actionType: "SEND_MESSAGE",
          actionContent: "Só passando pra confirmar horário…",
          executeAt: "2030-01-01T10:00:00",
          attempts: 0,
          lastError: null,
          resultText: null,
          cancelledAt: null,
          cancelledReason: null,
          createdAt: "2026-09-06T09:00:00",
          updatedAt: "2026-09-06T09:00:00",
        },
      ],
      page: 0,
      pageSize: 30,
      totalElements: 1,
      totalPages: 1,
    });
    render(
      <ChatThread
        detail={detail("AUTOMATIC")}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
      />,
    );

    expect(screen.getByText("Próximo follow-up")).toBeTruthy();
    expect(screen.getByText(/Só passando pra confirmar horário/)).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: /Cancelar/i }));
    expect(cancelFollowUpMutateMock).toHaveBeenCalledWith("fu-1");
  });

  it("desabilita o agendamento de follow-up em atendimento humano", () => {
    render(
      <ChatThread
        detail={detail("HUMAN")}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
      />,
    );

    const button = option(/Agendar follow-up/i)!;
    expect(button.getAttribute("aria-disabled")).toBe("true");
    expect(button.textContent).toContain("Follow-ups automáticos ficam suspensos");
  });

  it("não mostra o botão de agendamento sem a permissão omnichannel:followup", () => {
    canFollowUpManageMock.mockReturnValue(false);
    render(
      <ChatThread
        detail={detail("AUTOMATIC")}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
      />,
    );

    expect(option(/Agendar follow-up/i)).toBeNull();
  });

  it("não mostra o painel de follow-ups sem nenhuma permissão de follow-up", () => {
    canFollowUpReadMock.mockReturnValue(false);
    canFollowUpManageMock.mockReturnValue(false);
    render(
      <ChatThread
        detail={detail("AUTOMATIC")}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
      />,
    );

    expect(screen.queryByText("Nenhum follow-up agendado.")).toBeNull();
    expect(screen.queryByText("Próximo follow-up")).toBeNull();
  });

  it("ageenda um follow-up pelo diálogo com data/hora normalizada", () => {
    render(
      <ChatThread
        detail={detail("AUTOMATIC")}
        isLoading={false}
        canSend={true}
        onSend={vi.fn()}
        sending={false}
      />,
    );

    fireEvent.click(option(/Agendar follow-up/i)!);

    fireEvent.change(screen.getByLabelText("Data e hora do envio"), {
      target: { value: "2030-01-01T10:00" },
    });
    fireEvent.change(screen.getByLabelText("Mensagem do follow-up"), {
      target: { value: "Seguir com o contato" },
    });
    fireEvent.click(screen.getByRole("button", { name: /^Agendar$/i }));

    expect(createFollowUpMutateMock).toHaveBeenCalledTimes(1);
    expect(createFollowUpMutateMock.mock.calls[0][0]).toEqual({
      conversationId: "conv-1",
      content: "Seguir com o contato",
      executeAt: "2030-01-01T10:00",
    });
  });
});

describe("ChatThread (layout ClickMassa - Fase 2)", () => {
  const props = { isLoading: false, canSend: true, onSend: vi.fn(), sending: false };

  beforeEach(() => {
    acceptMutateMock.mockReset();
    resolveMutateMock.mockReset();
    canTakeoverMock.mockReturnValue(true);
    canSuggestMock.mockReturnValue(true);
    canFollowUpReadMock.mockReturnValue(false);
    canFollowUpManageMock.mockReturnValue(false);
    followUpsDataMock.mockReturnValue(undefined);
  });

  it("sem dono troca o campo de digitação pela barra Aceitar", () => {
    render(<ChatThread {...props} detail={detail("AUTOMATIC", { assigneeId: null })} />);

    expect(screen.getByText("Conversa aguardando atendimento")).toBeTruthy();
    expect(screen.queryByPlaceholderText("Escreva sua mensagem…")).toBeNull();
    expect(screen.getByText("Sem responsável")).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: "Aceitar" }));
    expect(acceptMutateMock).toHaveBeenCalledWith("conv-1");
  });

  it("com dono libera o campo e mostra o atendente", () => {
    render(<ChatThread {...props} detail={detail("HUMAN")} />);

    expect(screen.getByPlaceholderText("Escreva sua mensagem…")).toBeTruthy();
    expect(screen.queryByText("Conversa aguardando atendimento")).toBeNull();
    expect(screen.getByText("Ana Lima")).toBeTruthy();
  });

  it("Resolver chama o servidor e some quando já resolvida", () => {
    const { unmount } = render(<ChatThread {...props} detail={detail("HUMAN")} />);
    fireEvent.click(screen.getByRole("button", { name: /Finalizar/ }));
    fireEvent.change(screen.getByLabelText("Motivo"), { target: { value: "r-1" } });
    fireEvent.change(screen.getByLabelText("Observação (opcional)"), { target: { value: " ok " } });
    fireEvent.click(screen.getByRole("button", { name: "Finalizar conversa" }));
    expect(resolveMutateMock.mock.lastCall?.[0]).toEqual({
      conversationId: "conv-1",
      request: { closeReasonId: "r-1", note: "ok" },
    });
    unmount();

    render(<ChatThread {...props} detail={detail("HUMAN", { status: "CLOSED" })} />);
    expect(screen.queryByRole("button", { name: /Finalizar/ })).toBeNull();
  });

  it("mostra o chip de 1ª resposta", () => {
    render(
      <ChatThread
        {...props}
        detail={detail("HUMAN", { firstResponseAt: "2026-09-05T10:02:00" })}
      />,
    );
    expect(screen.getByText("Tempo até responder: 7 min")).toBeTruthy();
  });

  it("mostra o envio em andamento e deixa tentar de novo quando falha", () => {
    const base = { ...detail("HUMAN").messages.content[0], direction: "OUTBOUND" as const };
    const messages = [
      { ...base, id: "m-2", body: "Saindo", status: "PENDING" as const },
      { ...base, id: "m-3", body: "Falhou", status: "FAILED" as const, providerError: "HTTP 500" },
    ];
    const withMessages = detail("HUMAN", {
      messages: { content: messages, page: 0, pageSize: 30, totalElements: 2, totalPages: 1 },
    });
    const { rerender } = render(<ChatThread {...props} detail={withMessages} />);

    expect(screen.getByText(/Enviando…/)).toBeTruthy();
    expect(screen.getByText(/Não enviada/)).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Tentar de novo" }));
    expect(retryMutateMock).toHaveBeenCalledWith({ conversationId: "conv-1", messageId: "m-3" });

    rerender(<ChatThread {...props} canSend={false} detail={withMessages} />);
    expect(screen.queryByRole("button", { name: "Tentar de novo" })).toBeNull();
  });

  it("encaminha para outra pessoa, sem listar o responsável atual", () => {
    render(<ChatThread {...props} detail={detail("HUMAN")} />);
    fireEvent.click(screen.getByRole("button", { name: "Encaminhar" }));
    expect(screen.queryByRole("button", { name: "Ana Lima" })).toBeNull();

    fireEvent.change(screen.getByLabelText("Encaminhar para…"), { target: { value: "joao" } });
    fireEvent.click(screen.getByRole("button", { name: "João Souza" }));
    expect(actionMutateMock.mock.lastCall?.[0]).toEqual({
      conversationId: "conv-1",
      action: { type: "assign", userId: "user-2" },
    });

    fireEvent.click(screen.getByRole("button", { name: "Encaminhar" }));
    fireEvent.click(screen.getByRole("button", { name: "Tirar responsável" }));
    expect(actionMutateMock.mock.lastCall?.[0].action).toEqual({ type: "unassign" });
  });

  it("menu Opções marca como não lida e volta para Aguardando", () => {
    render(<ChatThread {...props} detail={detail("HUMAN")} />);
    fireEvent.keyDown(screen.getByRole("button", { name: "Opções" }), { key: "Enter" });
    fireEvent.click(screen.getByRole("menuitem", { name: "Marcar como não lida" }));
    expect(actionMutateMock.mock.lastCall?.[0].action).toEqual({ type: "unread" });

    fireEvent.keyDown(screen.getByRole("button", { name: "Opções" }), { key: "Enter" });
    fireEvent.click(screen.getByRole("menuitem", { name: "Voltar para Aguardando" }));
    expect(actionMutateMock.mock.lastCall?.[0].action).toEqual({ type: "pending" });
  });

  it("mostra os marcos da conversa na linha do tempo", () => {
    eventsMock.mockReturnValueOnce([
      {
        id: "ev-1",
        type: "ASSIGNED",
        actorId: "user-1",
        actorName: "Ana",
        detail: "Bruno",
        createdAt: "2026-09-05T10:05:00",
      },
    ]);
    render(<ChatThread {...props} detail={detail("HUMAN")} />);
    expect(screen.getByText(/Ana encaminhou para Bruno/)).toBeTruthy();
  });

  it("marca mensagens da IA e do fluxo e mostra o nome do atendente", () => {
    const base = detail("AUTOMATIC").messages.content[0];
    const messages = [
      base,
      { ...base, id: "m-2", direction: "OUTBOUND" as const, origin: "AI" as const, body: "Olá!" },
      {
        ...base,
        id: "m-3",
        direction: "OUTBOUND" as const,
        origin: "AI" as const,
        body: "Posso ajudar?",
      },
      {
        ...base,
        id: "m-4",
        direction: "OUTBOUND" as const,
        origin: "FLOW" as const,
        senderName: "Follow-up",
        body: "Lembrete",
      },
      {
        ...base,
        id: "m-5",
        direction: "OUTBOUND" as const,
        origin: "AGENT" as const,
        senderName: "Bruno",
        body: "Oi, aqui é o Bruno",
      },
    ];
    render(
      <ChatThread
        {...props}
        detail={detail("AUTOMATIC", {
          messages: { content: messages, page: 0, pageSize: 30, totalElements: 5, totalPages: 1 },
        })}
      />,
    );

    // Etiqueta em cada bolha automática + um marcador por bloco (IA e fluxo).
    expect(screen.getAllByText("Assistente")).toHaveLength(3);
    expect(screen.getAllByText("Chatbot")).toHaveLength(2);
    expect(screen.getAllByText(/^Atendimento · /)).toHaveLength(2);
    expect(screen.getByText("Follow-up")).toBeTruthy();
    expect(screen.getByText("Bruno")).toBeTruthy();
  });
});

describe("ChatThread (filas)", () => {
  const props = { isLoading: false, canSend: true, onSend: vi.fn(), sending: false };

  beforeEach(() => {
    moveQueueMutateMock.mockReset();
    canFollowUpReadMock.mockReturnValue(false);
    canFollowUpManageMock.mockReturnValue(false);
  });

  it("transfere a conversa de fila e volta para Geral", () => {
    render(
      <ChatThread
        {...props}
        detail={detail("HUMAN", { queueId: "q-1", queueName: "Comercial" })}
      />,
    );
    const select = screen.getByLabelText("Setor da conversa") as HTMLSelectElement;
    expect(select.value).toBe("q-1");

    fireEvent.change(select, { target: { value: "q-2" } });
    expect(moveQueueMutateMock).toHaveBeenCalledWith({ conversationId: "conv-1", queueId: "q-2" });

    fireEvent.change(select, { target: { value: "" } });
    expect(moveQueueMutateMock).toHaveBeenLastCalledWith({
      conversationId: "conv-1",
      queueId: null,
    });
  });
});

describe("ChatThread (adiar)", () => {
  const props = { isLoading: false, canSend: true, onSend: vi.fn(), sending: false };

  beforeEach(() => {
    snoozeMutateMock.mockReset();
    canFollowUpReadMock.mockReturnValue(false);
    canFollowUpManageMock.mockReturnValue(false);
  });

  it("recusa horário no passado e adia para a data escolhida", () => {
    render(<ChatThread {...props} detail={detail("HUMAN")} />);
    fireEvent.click(option("Colocar em espera")!);
    const submit = () => fireEvent.submit(screen.getByLabelText("Outra data e hora"));

    fireEvent.change(screen.getByLabelText("Outra data e hora"), {
      target: { value: "2020-01-01T10:00" },
    });
    submit();
    expect(screen.getByRole("alert").textContent).toBe("Escolha um horário no futuro.");
    expect(snoozeMutateMock).not.toHaveBeenCalled();

    fireEvent.change(screen.getByLabelText("Outra data e hora"), {
      target: { value: "2099-01-01T10:00" },
    });
    submit();
    expect(snoozeMutateMock.mock.calls[0][0]).toEqual({
      conversationId: "conv-1",
      until: toServerDateTime(new Date("2099-01-01T10:00")),
    });
  });

  it("oferece atalhos e mostra o prazo da conversa adiada", () => {
    render(
      <ChatThread {...props} detail={detail("HUMAN", { snoozedUntil: "2099-01-01T10:00:00" })} />,
    );
    expect(screen.getByText(/Em espera até/)).toBeTruthy();

    fireEvent.click(option("Colocar em espera")!);
    fireEvent.click(screen.getByRole("button", { name: "Em 1 hora" }));
    expect(snoozeMutateMock).toHaveBeenCalledTimes(1);
  });
});

describe("ChatThread (grupo)", () => {
  it("identifica o grupo e não oferece IA nem follow-up", () => {
    canTakeoverMock.mockReturnValue(true);
    canFollowUpManageMock.mockReturnValue(true);
    render(
      <ChatThread
        isLoading={false}
        canSend
        onSend={vi.fn()}
        sending={false}
        detail={detail("HUMAN", { isGroup: true, externalPhone: "120363000000@g.us" })}
      />,
    );
    expect(screen.getByText("Grupo 0000")).toBeTruthy();
    expect(screen.getByLabelText("Grupo")).toBeTruthy();
    expect(option(/Devolver para IA/)).toBeNull();
    expect(option(/Agendar follow-up/)).toBeNull();
  });
});

describe("ChatThread (pesquisa nas mensagens)", () => {
  it("destaca o termo, navega e pede as mensagens antigas", async () => {
    const results = [
      { id: "m-1", createdAt: "2026-09-05T10:00:00", position: 0 },
      { id: "m-old", createdAt: "2026-08-01T10:00:00", position: 80 },
    ];
    searchMock.mockImplementation((_id: string, q: string) => ({
      data: q === "horário" ? results : undefined,
      isFetching: false,
      isError: false,
    }));
    const onNeedMessages = vi.fn();
    render(
      <ChatThread
        isLoading={false}
        canSend
        onSend={vi.fn()}
        sending={false}
        onNeedMessages={onNeedMessages}
        detail={detail("HUMAN")}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: "Buscar nesta conversa" }));
    fireEvent.change(screen.getByLabelText("Texto a buscar"), {
      target: { value: "horário" },
    });

    expect(await screen.findByText("1 de 2")).toBeTruthy();
    expect(screen.getByText("horário").tagName).toBe("MARK");

    fireEvent.click(screen.getByRole("button", { name: "Resultado mais antigo" }));
    expect(screen.getByText("2 de 2")).toBeTruthy();
    expect(onNeedMessages).toHaveBeenLastCalledWith(90);

    fireEvent.click(screen.getByRole("button", { name: "Fechar busca" }));
    expect(screen.queryByLabelText("Texto a buscar")).toBeNull();
    expect(document.querySelector("mark")).toBeNull();
  });
});

describe("Campo de mensagem: anotação e atalhos", () => {
  const onSend = vi.fn();
  const view = (over: Partial<ConversationDetail> = {}, canSend = true) => (
    <ChatThread
      isLoading={false}
      sending={false}
      canSend={canSend}
      onSend={onSend}
      detail={detail("HUMAN", { contactName: "Maria Souza", ...over })}
    />
  );
  const input = () => screen.getByPlaceholderText("Escreva sua mensagem…") as HTMLTextAreaElement;

  beforeEach(() => {
    onSend.mockReset();
    changeNoteMutateMock.mockReset();
    notesMock.mockReturnValue([]);
    canFollowUpReadMock.mockReturnValue(false);
    canFollowUpManageMock.mockReturnValue(false);
  });

  it("põe o emoji onde está o cursor", () => {
    render(view());
    fireEvent.change(input(), { target: { value: "Oi tudo bem" } });
    input().setSelectionRange(2, 2);
    fireEvent.click(screen.getByRole("button", { name: "Emojis" }));
    fireEvent.click(screen.getByRole("button", { name: "👋" }));
    expect(input().value).toBe("Oi👋 tudo bem");
  });

  it("Enter envia e Shift+Enter não", () => {
    render(view());
    fireEvent.change(input(), { target: { value: "oi" } });
    fireEvent.keyDown(input(), { key: "Enter", shiftKey: true });
    expect(onSend).not.toHaveBeenCalled();
    fireEvent.keyDown(input(), { key: "Enter" });
    expect(onSend).toHaveBeenCalledWith("oi");
    expect(input().value).toBe("");
  });

  it("envia o arquivo com o texto como legenda e só limpa depois de enviar", () => {
    render(view());
    const file = new File(["x"], "orcamento.pdf", { type: "application/pdf" });
    fireEvent.change(screen.getByLabelText("Escolher arquivo"), { target: { files: [file] } });
    const field = screen.getByLabelText("Escreva sua mensagem…") as HTMLTextAreaElement;
    fireEvent.change(field, { target: { value: "Segue o orçamento" } });
    fireEvent.keyDown(field, { key: "Enter" });

    const [vars, options] = sendMediaMutateMock.mock.calls[0];
    expect(vars).toEqual({ file, caption: "Segue o orçamento" });
    expect(screen.getByText("orcamento.pdf")).toBeTruthy();
    act(() => options.onSuccess());
    expect(screen.queryByText("orcamento.pdf")).toBeNull();
    expect(field.value).toBe("");
  });

  it("anotação vai só para a equipe e só limpa depois de gravar", () => {
    render(view());
    fireEvent.click(screen.getByRole("button", { name: "Anotação da equipe" }));
    const note = screen.getByPlaceholderText(
      "Escreva uma anotação para a equipe…",
    ) as HTMLTextAreaElement;
    fireEvent.change(note, { target: { value: "/pix combinado" } });
    fireEvent.keyDown(note, { key: "Enter" });

    expect(onSend).not.toHaveBeenCalled();
    expect(changeNoteMutateMock.mock.lastCall?.[0]).toEqual({
      type: "add",
      body: "/pix combinado",
    });
    expect(note.value).toBe("/pix combinado");
    act(() => changeNoteMutateMock.mock.lastCall?.[1].onSuccess());
    expect(note.value).toBe("");
  });

  it("a barra abre os atalhos; Enter preenche com o nome e não envia", () => {
    render(view());
    fireEvent.change(input(), { target: { value: "/" } });
    expect(within(screen.getByRole("listbox")).getAllByRole("option")).toHaveLength(2);
    fireEvent.keyDown(input(), { key: "ArrowDown" });
    expect(
      within(screen.getByRole("listbox")).getByRole("option", { selected: true }).textContent,
    ).toContain("/pix");
    fireEvent.change(input(), { target: { value: "/end" } });
    fireEvent.keyDown(input(), { key: "Enter" });

    expect(input().value).toBe("Olá Maria, ficamos na Rua A.");
    expect(onSend).not.toHaveBeenCalled();
    expect(screen.queryByRole("listbox")).toBeNull();
  });

  it("o rascunho não passa para outra conversa", () => {
    const { rerender } = render(view());
    fireEvent.change(input(), { target: { value: "para a Maria" } });
    rerender(view({ id: "conv-2" }));
    expect(input().value).toBe("");
  });

  it("mostra a anotação e apaga só com confirmação", () => {
    notesMock.mockReturnValue([
      {
        id: "n-1",
        body: "Prefere manhã",
        authorName: "Ana",
        createdAt: "2026-09-05T11:00:00",
        canDelete: true,
      },
    ]);
    render(view());
    expect(screen.getByText("Prefere manhã")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Apagar anotação" }));
    expect(changeNoteMutateMock).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole("button", { name: "Remover" }));
    expect(changeNoteMutateMock.mock.lastCall?.[0]).toEqual({ type: "delete", id: "n-1" });
  });

  it("com a janela de 24h fechada, não deixa escrever ao cliente, só anotar", () => {
    render(view({ window: { expiresAt: "2026-01-01T09:00:00" } }));
    expect(screen.getByText(/Janela de 24h fechada/)).toBeTruthy();
    expect(screen.queryByPlaceholderText("Escreva sua mensagem…")).toBeNull();
    expect(screen.getByText(/o cliente não vê/)).toBeTruthy();
  });

  it("programa o texto do campo e só o limpa depois de gravar", () => {
    render(view());
    fireEvent.change(input(), { target: { value: "Até amanhã!" } });
    fireEvent.click(screen.getByRole("button", { name: "Programar envio" }));
    fireEvent.change(screen.getByLabelText("Quando"), { target: { value: "2099-01-31T09:00" } });
    fireEvent.click(screen.getByRole("button", { name: "Programar" }));
    const [change, options] = scheduleMutateMock.mock.lastCall!;
    expect(change.request.body).toBe("Até amanhã!");
    expect(input().value).toBe("Até amanhã!");
    act(() => options.onSuccess());
    expect(input().value).toBe("");
  });
});
