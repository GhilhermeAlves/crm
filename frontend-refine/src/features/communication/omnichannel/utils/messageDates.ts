// Datas do Inbox. Desde a V169 o backend grava e serializa no horário de
// Brasília, sem fuso ("2026-10-19T02:11:49.764"). O Brasil não tem horário de
// verão desde 2019, então o deslocamento é fixo.
const SERVER_OFFSET = "-03:00";
const SERVER_OFFSET_MS = 3 * 60 * 60 * 1000;

const HAS_ZONE = /(Z|[+-]\d{2}:?\d{2})$/i;

export function parseServerDate(value: string): Date {
  return new Date(HAS_ZONE.test(value) ? value : `${value}${SERVER_OFFSET}`);
}

/** Data no formato que o servidor espera: horário de Brasília, sem fuso ("2026-12-10T09:00:00"). */
export function toServerDateTime(date: Date): string {
  return new Date(date.getTime() - SERVER_OFFSET_MS).toISOString().slice(0, 19);
}

function startOfDay(date: Date): number {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate()).getTime();
}

function daysAgo(date: Date, now: Date): number {
  return Math.round((startOfDay(now) - startOfDay(date)) / 86_400_000);
}

/** Horário da mensagem: "14:05". */
export function formatMessageTime(value: string): string {
  return parseServerDate(value).toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" });
}

/** Data e hora de um marco: "10/12/2026, 14:05". */
export function formatEventDate(value: string): string {
  return parseServerDate(value).toLocaleString("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
}

/** Chave do dia (local) para agrupar mensagens. */
export function messageDayKey(value: string): string {
  const d = parseServerDate(value);
  return `${d.getFullYear()}-${d.getMonth()}-${d.getDate()}`;
}

/** Separador de dia no chat: "Hoje", "Ontem", "segunda-feira" (última semana) ou "12/10/2026". */
export function formatDaySeparator(value: string, now: Date = new Date()): string {
  const date = parseServerDate(value);
  const diff = daysAgo(date, now);
  if (diff === 0) return "Hoje";
  if (diff === 1) return "Ontem";
  if (diff > 1 && diff < 7) return date.toLocaleDateString("pt-BR", { weekday: "long" });
  return date.toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit", year: "numeric" });
}

/** Horário na lista de conversas: "14:05" (hoje), "Ontem" ou "12/10/26". */
export function formatConversationTimestamp(value: string, now: Date = new Date()): string {
  const date = parseServerDate(value);
  const diff = daysAgo(date, now);
  if (diff === 0) return formatMessageTime(value);
  if (diff === 1) return "Ontem";
  return date.toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit", year: "2-digit" });
}
