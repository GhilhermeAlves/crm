import { describe, it, expect } from "vitest";
import {
  conversationTitle,
  countByTab,
  formatRelativeTime,
  formatWait,
  initials,
  isInTab,
  isWaiting,
  matchesSearch,
  sortConversations,
} from "@/features/communication/omnichannel/utils/inbox";
import type { Conversation } from "@/features/communication/omnichannel/types/omnichannel.types";

function conv(over: Partial<Conversation> = {}): Conversation {
  return {
    id: "c1",
    channelId: "ch1",
    contactId: null,
    externalPhone: "+55 11 99999-0001",
    status: "OPEN",
    mode: "AUTOMATIC",
    lastMessageAt: "2026-12-09T12:00:00Z",
    lastMessage: "Oi",
    unreadCount: 0,
    createdAt: "2026-12-09T11:00:00Z",
    ...over,
  };
}

describe("abas do Inbox", () => {
  it("deriva as abas de mode, status e não lidas", () => {
    expect(isInTab(conv({ mode: "AUTOMATIC" }), "AI")).toBe(true);
    expect(isInTab(conv({ mode: "HUMAN" }), "MINE")).toBe(true);
    expect(isInTab(conv({ mode: "HUMAN" }), "PENDING")).toBe(false);
    expect(isInTab(conv({ mode: "HUMAN", unreadCount: 2 }), "PENDING")).toBe(true);
    expect(isInTab(conv({ mode: "AUTOMATIC", unreadCount: 2 }), "PENDING")).toBe(false);
    const closed = conv({ status: "CLOSED", mode: "HUMAN", unreadCount: 1 });
    expect(isInTab(closed, "RESOLVED")).toBe(true);
    expect(isInTab(closed, "MINE")).toBe(false);
    expect(isInTab(closed, "PENDING")).toBe(false);
  });

  it("Adiadas fica vazia na Fase 1", () => {
    expect(isInTab(conv(), "SNOOZED")).toBe(false);
  });

  it("conta cada aba", () => {
    const counts = countByTab([
      conv({ mode: "AUTOMATIC" }),
      conv({ mode: "HUMAN" }),
      conv({ mode: "HUMAN", unreadCount: 3 }),
      conv({ status: "CLOSED" }),
    ]);
    expect(counts).toEqual({ MINE: 2, PENDING: 1, AI: 1, SNOOZED: 0, RESOLVED: 1 });
  });
});

describe("busca local", () => {
  it("acha por telefone ignorando formatação", () => {
    expect(matchesSearch(conv(), "99999 0001")).toBe(true);
    expect(matchesSearch(conv(), "8888")).toBe(false);
  });

  it("acha por nome sem acento e caixa quando o nome existe", () => {
    const c = conv({ contactName: "José Antônio" });
    expect(matchesSearch(c, "jose anto")).toBe(true);
    expect(matchesSearch(conv(), "jose")).toBe(false);
  });

  it("busca vazia aceita tudo", () => {
    expect(matchesSearch(conv(), "  ")).toBe(true);
  });
});

describe("apresentação", () => {
  const now = new Date("2026-12-09T12:10:00Z");

  it("usa o nome e cai no telefone", () => {
    expect(conversationTitle(conv({ contactName: "Ana" }))).toBe("Ana");
    expect(conversationTitle(conv({ contactName: "  " }))).toBe("+55 11 99999-0001");
  });

  it("gera iniciais do nome ou dígitos do telefone", () => {
    expect(initials("maria da silva")).toBe("MS");
    expect(initials("Ana")).toBe("A");
    expect(initials("+55 11 99999-0001")).toBe("01");
  });

  it("formata horário relativo", () => {
    expect(formatRelativeTime("2026-12-09T12:09:40Z", now)).toBe("agora");
    expect(formatRelativeTime("2026-12-09T12:07:00Z", now)).toBe("3m");
    expect(formatRelativeTime("2026-12-09T10:00:00Z", now)).toBe("2h");
  });

  it("formata o tempo de espera", () => {
    expect(formatWait(4)).toBe("4 min");
    expect(formatWait(65)).toBe("1h 05");
    expect(formatWait(60 * 50)).toBe("2d");
  });

  it("só considera esperando conversa aberta com não lidas", () => {
    expect(isWaiting(conv({ unreadCount: 1 }))).toBe(true);
    expect(isWaiting(conv())).toBe(false);
    expect(isWaiting(conv({ unreadCount: 1, status: "CLOSED" }))).toBe(false);
  });

  it("ordena por recentes ou antigas", () => {
    const a = conv({ id: "a", lastMessageAt: "2026-12-09T10:00:00Z" });
    const b = conv({ id: "b", lastMessageAt: "2026-12-09T11:00:00Z" });
    expect(sortConversations([a, b], "RECENT").map((c) => c.id)).toEqual(["b", "a"]);
    expect(sortConversations([b, a], "OLDEST").map((c) => c.id)).toEqual(["a", "b"]);
  });
});
