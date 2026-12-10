// Apresentação do Inbox no layout ClickMassa. Abas, busca e ordenação são do
// servidor; aqui ficam nomes, iniciais e tempos.
import { t } from "@/i18n";
import type {
  Conversation,
  ConversationQueueState,
  InboxTabCounts,
  MessageOrigin,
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

/** Setor padrão quando a conversa não tem fila. */
export const DEFAULT_QUEUE_NAME = t("sector.default");

const digitsOnly = (value: string) => value.replace(/\D/g, "");

/** Contagens completas (o servidor pode omitir abas zeradas). */
export function normalizeCounts(counts?: Partial<InboxTabCounts>): InboxTabCounts {
  return {
    MINE: counts?.MINE ?? 0,
    PENDING: counts?.PENDING ?? 0,
    AI: counts?.AI ?? 0,
    SNOOZED: counts?.SNOOZED ?? 0,
    RESOLVED: counts?.RESOLVED ?? 0,
    ALL: counts?.ALL ?? 0,
  };
}

/** Nome do contato, quando existir; senão o telefone (ou "Grupo" e o fim do id). */
export function conversationTitle(
  c: Pick<Conversation, "contactName" | "externalPhone"> & { isGroup?: boolean },
): string {
  if (c.isGroup) return t("conv.groupName", { id: digitsOnly(c.externalPhone).slice(-4) });
  return c.contactName?.trim() || c.externalPhone;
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

/** Minutos inteiros entre duas datas do servidor (ou até agora), nunca negativo. */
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

/** Desde quando o contato espera resposta (só conversas abertas). */
export function waitingSince(c: Pick<Conversation, "status" | "waitingSince">): string | null {
  return c.status !== "CLOSED" ? c.waitingSince : null;
}

/** Minutos até a 1ª resposta da conversa; null se ainda não respondida. */
export function firstResponseMinutes(
  createdAt: string,
  firstResponseAt: string | null,
): number | null {
  if (!firstResponseAt) return null;
  return minutesSince(createdAt, parseServerDate(firstResponseAt));
}

/** Mensagens geradas automaticamente ganham etiqueta na bolha. */
export function isAutomaticOrigin(origin: MessageOrigin | undefined): origin is "AI" | "FLOW" {
  return origin === "AI" || origin === "FLOW";
}
