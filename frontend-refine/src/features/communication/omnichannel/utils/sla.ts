import { t } from "@/i18n";
import type { ConversationSla } from "../types/omnichannel.types";
import { formatWait, minutesSince } from "./inbox";
import { parseServerDate } from "./messageDates";
import { formatSnooze } from "./snooze";

export type SlaLevel = "ok" | "attention" | "critical";
export type SlaStatus = { level: SlaLevel; text: string };

function levelOf(attentionAt: string | null, criticalAt: string, now: Date): SlaLevel {
  if (now >= parseServerDate(criticalAt)) return "critical";
  return attentionAt && now >= parseServerDate(attentionAt) ? "attention" : "ok";
}

/**
 * O prazo que importa agora: o da resposta, enquanto ninguém respondeu; depois, o de
 * finalizar. null com a contagem parada, porque o limite ainda vai andar.
 */
export function slaStatus(
  sla: ConversationSla | null | undefined,
  now: Date = new Date(),
): SlaStatus | null {
  if (!sla || sla.paused) return null;
  const first = !sla.firstRespondedAt && !!sla.firstCriticalAt;
  const criticalAt = first ? sla.firstCriticalAt : sla.resolutionCriticalAt;
  if (!criticalAt) return null;
  const level = levelOf(first ? sla.firstAttentionAt : sla.resolutionAttentionAt, criticalAt, now);
  if (level === "critical") {
    const time = formatWait(minutesSince(criticalAt, now));
    return { level, text: t(first ? "sla.late" : "sla.lateResolution", { time }) };
  }
  const time = formatSnooze(criticalAt, now);
  return { level, text: t(first ? "sla.respondBy" : "sla.resolveBy", { time }) };
}
