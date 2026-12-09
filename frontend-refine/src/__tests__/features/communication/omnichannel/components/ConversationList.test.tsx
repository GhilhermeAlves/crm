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

  it("usa o telefone sem nome e não mostra cronômetro sem não lidas", () => {
    render(
      <ConversationList
        conversations={[conv({ lastMessageAt: "2026-12-09T11:00:00Z" })]}
        isLoading={false}
        activeId={null}
        onSelect={vi.fn()}
      />,
    );

    expect(screen.getByText("5511999990001")).toBeTruthy();
    expect(screen.queryByTitle(/Aguardando há/)).toBeNull();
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
