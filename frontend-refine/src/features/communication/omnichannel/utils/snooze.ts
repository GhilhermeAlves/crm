// Atalhos e formatos do adiamento de conversas.
import { t } from "@/i18n";
import { formatDaySeparator, formatMessageTime, parseServerDate } from "./messageDates";

export type SnoozePreset = { label: string; until: Date };

const HOUR_MS = 60 * 60 * 1000;

function atNine(now: Date, daysAhead: number): Date {
  return new Date(now.getFullYear(), now.getMonth(), now.getDate() + daysAhead, 9, 0, 0);
}

/** Atalhos: 1h, 3h, amanhã às 9h e próxima segunda às 9h. */
export function snoozePresets(now: Date = new Date()): SnoozePreset[] {
  const toMonday = (8 - now.getDay()) % 7 || 7;
  const presets = [
    { label: t("snooze.preset.oneHour"), until: new Date(now.getTime() + HOUR_MS) },
    { label: t("snooze.preset.threeHours"), until: new Date(now.getTime() + 3 * HOUR_MS) },
    { label: t("snooze.preset.tomorrow"), until: atNine(now, 1) },
  ];
  // No domingo, "amanhã" já é segunda.
  if (toMonday > 1)
    presets.push({ label: t("snooze.preset.monday"), until: atNine(now, toMonday) });
  return presets;
}

/** A conversa ainda está adiada? */
export function isSnoozed(snoozedUntil: string | null, now: Date = new Date()): boolean {
  return !!snoozedUntil && parseServerDate(snoozedUntil).getTime() > now.getTime();
}

/** "14:05" se for hoje; senão "10/12 09:00". */
export function formatSnooze(value: string, now: Date = new Date()): string {
  const time = formatMessageTime(value);
  if (formatDaySeparator(value, now) === "Hoje") return time;
  const day = parseServerDate(value).toLocaleDateString("pt-BR", {
    day: "2-digit",
    month: "2-digit",
  });
  return `${day} ${time}`;
}
