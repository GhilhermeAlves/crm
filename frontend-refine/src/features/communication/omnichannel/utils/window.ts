import { t } from "@/i18n";
import type { MessageWindow } from "../types/omnichannel.types";
import { parseServerDate } from "./messageDates";
import { formatSnooze } from "./snooze";

export type WindowState = "open" | "closing" | "closed";

const CLOSING_MS = 2 * 60 * 60 * 1000;

/** Situação da janela de 24h; null nos canais que não têm janela. */
export function windowStatus(
  window: MessageWindow | null | undefined,
  now: Date = new Date(),
): { state: WindowState; text: string } | null {
  if (!window) return null;
  if (!window.expiresAt) return { state: "closed", text: t("window.never") };
  const left = parseServerDate(window.expiresAt).getTime() - now.getTime();
  if (left <= 0) return { state: "closed", text: t("window.closed") };
  const state = left <= CLOSING_MS ? "closing" : "open";
  const time = formatSnooze(window.expiresAt, now);
  return { state, text: t(state === "open" ? "window.open" : "window.closing", { time }) };
}
