// Regras do Inbox no layout ClickMassa (Fase 1): abas, busca e tempos
// derivados só dos campos que a API já devolve.
import type {
  Conversation,
  ConversationQueueState,
  InboxTabCounts,
} from "../types/omnichannel.types";
import { formatConversationTimestamp, parseServerDate } from "./messageDates";

export const INBOX_TABS: ConversationQueueState[] = [
  "MINE",
  "PENDING",
  "AI",
  "SNOOZED",
  "RESOLVED",
];

/** Até este tempo de espera o cronômetro fica verde; depois, laranja. */
export const WAIT_WARNING_MINUTES = 5;

/**
 * A conversa entra na aba? "Pendentes" é um recorte de "Meus" (humano com
 * mensagem não lida); "Adiadas" fica vazia até existir o adiamento (Fase 3).
 */
export function isInTab(c: Conversation, tab: ConversationQueueState): boolean {
  const open = c.status !== "CLOSED";
  switch (tab) {
    case "RESOLVED":
      return !open;
    case "AI":
      return open && c.mode === "AUTOMATIC";
    case "MINE":
      return open && c.mode === "HUMAN";
    case "PENDING":
      return open && c.mode === "HUMAN" && c.unreadCount > 0;
    case "SNOOZED":
      return false;
  }
}

export function countByTab(conversations: Conversation[]): InboxTabCounts {
  const counts: InboxTabCounts = { MINE: 0, PENDING: 0, AI: 0, SNOOZED: 0, RESOLVED: 0 };
  for (const c of conversations) {
    for (const tab of INBOX_TABS) {
      if (isInTab(c, tab)) counts[tab] += 1;
    }
  }
  return counts;
}

/** Nome do contato, quando existir; senão o telefone. */
export function conversationTitle(c: Pick<Conversation, "contactName" | "externalPhone">): string {
  return c.contactName?.trim() || c.externalPhone;
}

const digitsOnly = (value: string) => value.replace(/\D/g, "");

const normalize = (value: string) => value.normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase();

/** Busca local por telefone (só dígitos) ou nome (sem acento e caixa). */
export function matchesSearch(c: Conversation, query: string): boolean {
  const q = query.trim();
  if (!q) return true;
  const qDigits = digitsOnly(q);
  if (qDigits && digitsOnly(c.externalPhone).includes(qDigits)) return true;
  return !!c.contactName && normalize(c.contactName).includes(normalize(q));
}

export type InboxSort = "RECENT" | "OLDEST";

export function sortConversations(conversations: Conversation[], sort: InboxSort): Conversation[] {
  const time = (c: Conversation) =>
    c.lastMessageAt ? parseServerDate(c.lastMessageAt).getTime() : 0;
  return [...conversations].sort((a, b) =>
    sort === "RECENT" ? time(b) - time(a) : time(a) - time(b),
  );
}

/** Iniciais para o avatar: "Maria Souza" → "MS"; telefone → últimos 2 dígitos. */
export function initials(name: string): string {
  const words = name
    .trim()
    .split(/\s+/)
    .filter((w) => /[A-Za-zÀ-ÿ]/.test(w));
  if (words.length === 0) return digitsOnly(name).slice(-2) || "?";
  const first = words[0][0];
  const last = words.length > 1 ? words[words.length - 1][0] : "";
  return (first + last).toUpperCase();
}

/** Minutos inteiros desde a data (nunca negativo). */
export function minutesSince(value: string, now: Date = new Date()): number {
  return Math.max(0, Math.floor((now.getTime() - parseServerDate(value).getTime()) / 60_000));
}

/** Horário relativo da lista: "agora", "3m", "2h"; acima de 12h, o horário/data. */
export function formatRelativeTime(value: string, now: Date = new Date()): string {
  const minutes = minutesSince(value, now);
  if (minutes < 1) return "agora";
  if (minutes < 60) return `${minutes}m`;
  if (minutes < 12 * 60) return `${Math.floor(minutes / 60)}h`;
  return formatConversationTimestamp(value, now);
}

/** Tempo de espera do cronômetro: "4 min", "1h 05", "2d". */
export function formatWait(minutes: number): string {
  if (minutes < 60) return `${minutes} min`;
  if (minutes < 24 * 60) {
    return `${Math.floor(minutes / 60)}h ${String(minutes % 60).padStart(2, "0")}`;
  }
  return `${Math.floor(minutes / (24 * 60))}d`;
}

/**
 * Está esperando resposta? Na Fase 1 não há `waitingSince`: conta a partir da
 * última mensagem quando a conversa está aberta e tem mensagens não lidas.
 */
export function isWaiting(c: Conversation): boolean {
  return c.status !== "CLOSED" && c.unreadCount > 0 && !!c.lastMessageAt;
}
