import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { ConversationList } from "@/features/communication/omnichannel/components/ConversationList";
import type { Conversation } from "@/features/communication/omnichannel/types/omnichannel.types";

function conv(over: Partial<Conversation> = {}): Conversation {
  return {
    id: "c1",
    channelId: "ch1",
    contactId: null,
    externalPhone: "5511999990001",
    status: "OPEN",
    mode: "HUMAN",
    lastMessageAt: null,
    lastMessage: "Oi",
    unreadCount: 0,
    createdAt: "2026-12-09T11:00:00Z",
    contactName: null,
    contactAvatarUrl: null,
    channelName: "suporte",
    queueId: null,
    queueName: null,
    assigneeId: null,
    assigneeName: null,
    waitingSince: null,
    firstResponseAt: null,
    snoozedUntil: null,
    isGroup: false,
    ...over,
  };
}

describe("ConversationList", () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ["Date"] });
    vi.setSystemTime(new Date("2026-12-09T12:10:00Z"));
  });
  afterEach(() => vi.useRealTimers());

  it("ignora o contato sem abrir a conversa", () => {
    const onSelect = vi.fn();
    const onIgnore = vi.fn();
    const conversation = conv();
    render(
      <ConversationList
        conversations={[conversation]}
        isLoading={false}
        activeId={null}
        onSelect={onSelect}
        onIgnore={onIgnore}
      />,
    );

    fireEvent.click(screen.getByRole("button", { name: "Ignorar contato" }));

    expect(onIgnore).toHaveBeenCalledWith(conversation);
    expect(onSelect).not.toHaveBeenCalled();
  });

  it("fixa sem abrir a conversa e marca a fixada", () => {
    const onSelect = vi.fn();
    const onTogglePin = vi.fn();
    const pinned = conv({ id: "c2", pinned: true, contactName: "Ana" });
    render(
      <ConversationList
        conversations={[pinned, conv()]}
        isLoading={false}
        activeId={null}
        onSelect={onSelect}
        onTogglePin={onTogglePin}
      />,
    );

    expect(screen.getByLabelText("Fixada")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Desafixar conversa" }));
    fireEvent.click(screen.getByRole("button", { name: "Fixar conversa" }));
    expect(onTogglePin.mock.calls.map(([c]) => c.id)).toEqual(["c2", "c1"]);
    expect(onSelect).not.toHaveBeenCalled();
  });

  it("mostra se a última mensagem enviada foi lida ou falhou", () => {
    render(
      <ConversationList
        conversations={[
          conv({ id: "a", lastMessageDirection: "OUTBOUND", lastMessageStatus: "READ" }),
          conv({ id: "b", lastMessageDirection: "OUTBOUND", lastMessageStatus: "FAILED" }),
          conv({ id: "c", lastMessageDirection: "INBOUND", lastMessageStatus: "SENT" }),
        ]}
        isLoading={false}
        activeId={null}
        onSelect={vi.fn()}
      />,
    );

    expect(screen.getAllByLabelText("Lida")).toHaveLength(1);
    expect(screen.getAllByLabelText("Não enviada")).toHaveLength(1);
  });

  it("esconde a opção sem permissão", () => {
    render(
      <ConversationList
        conversations={[conv()]}
        isLoading={false}
        activeId={null}
        onSelect={vi.fn()}
      />,
    );

    expect(screen.queryByRole("button", { name: "Ignorar contato" })).toBeNull();
  });

  it("mostra iniciais, nome, prévia, horário relativo, não lidas e cronômetro", () => {
    const onSelect = vi.fn();
    const conversation = conv({
      contactName: "Maria Souza",
      lastMessage: "Quero agendar",
      lastMessageAt: "2026-12-09T12:07:00Z",
      waitingSince: "2026-12-09T12:07:00Z",
      unreadCount: 2,
    });
    render(
      <ConversationList
        conversations={[conversation]}
        isLoading={false}
        activeId={null}
        onSelect={onSelect}
      />,
    );

    expect(screen.getByText("MS")).toBeTruthy();
    expect(screen.getByText("Maria Souza")).toBeTruthy();
    expect(screen.getByText("Quero agendar")).toBeTruthy();
    expect(screen.getByText("3m")).toBeTruthy();
    expect(screen.getByLabelText("2 não lida(s)")).toBeTruthy();
    expect(screen.getByText("3 min").dataset.late).toBe("false");

    fireEvent.click(screen.getByText("Maria Souza"));
    expect(onSelect).toHaveBeenCalledWith(conversation);
  });

  it("usa o telefone sem nome e não mostra cronômetro quando já respondida", () => {
    render(
      <ConversationList
        conversations={[conv({ lastMessageAt: "2026-12-09T11:00:00Z", unreadCount: 1 })]}
        isLoading={false}
        activeId={null}
        onSelect={vi.fn()}
      />,
    );

    expect(screen.getByText("5511999990001")).toBeTruthy();
    expect(screen.queryByTitle(/Aguardando há/)).toBeNull();
  });

  it("mostra canal e fila no rodapé, com Geral quando não há fila", () => {
    render(
      <ConversationList
        conversations={[
          conv({ id: "a", lastMessage: "A" }),
          conv({ id: "b", lastMessage: "B", queueName: "Comercial" }),
        ]}
        isLoading={false}
        activeId={null}
        onSelect={vi.fn()}
      />,
    );

    expect(screen.getByText("suporte · Geral")).toBeTruthy();
    expect(screen.getByText("suporte · Comercial")).toBeTruthy();
  });

  it("fica laranja depois de 5 minutos de espera e mostra ícone de grupo", () => {
    render(
      <ConversationList
        conversations={[conv({ waitingSince: "2026-12-09T12:00:00Z", isGroup: true })]}
        isLoading={false}
        activeId={null}
        onSelect={vi.fn()}
      />,
    );

    expect(screen.getByText("10 min").dataset.late).toBe("true");
    expect(screen.getByLabelText("Grupo")).toBeTruthy();
  });

  it("aceita a conversa sem dono direto da lista, sem abrir pelo item", () => {
    const onSelect = vi.fn();
    const onAccept = vi.fn();
    const semDono = conv({ id: "a", assigneeId: null, contactName: "Maria Souza" });
    render(
      <ConversationList
        conversations={[semDono, conv({ id: "b", assigneeId: "u1", lastMessage: "B" })]}
        isLoading={false}
        activeId={null}
        onSelect={onSelect}
        onAccept={onAccept}
      />,
    );

    const buttons = screen.getAllByRole("button", { name: /^Aceitar conversa/ });
    expect(buttons).toHaveLength(1);
    fireEvent.click(buttons[0]);
    expect(onAccept).toHaveBeenCalledWith(semDono);
    expect(onSelect).not.toHaveBeenCalled();
  });

  it("não mostra Aceitar sem permissão nem em conversa resolvida", () => {
    render(
      <ConversationList
        conversations={[conv({ assigneeId: null, status: "CLOSED" })]}
        isLoading={false}
        activeId={null}
        onSelect={vi.fn()}
        onAccept={vi.fn()}
      />,
    );

    expect(screen.queryByRole("button", { name: /^Aceitar conversa/ })).toBeNull();
  });

  it("mostra o estado vazio da aba", () => {
    render(
      <ConversationList
        conversations={[]}
        isLoading={false}
        activeId={null}
        onSelect={vi.fn()}
        emptyTitle="Nada adiado"
      />,
    );

    expect(screen.getByText("Nada adiado")).toBeTruthy();
  });
});
