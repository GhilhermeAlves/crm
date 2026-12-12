import { t } from "@/i18n";
import type { ConversationEvent, Message } from "../types/omnichannel.types";
import { parseServerDate } from "./messageDates";

const time = (value: string) => parseServerDate(value).getTime();

/**
 * Encaixa os marcos entre as mensagens. Com mensagens antigas ainda não carregadas,
 * os marcos anteriores à primeira da tela ficam de fora (apareceriam fora do lugar).
 */
export function placeEvents<T extends { createdAt: string }>(
  messages: Message[],
  events: T[],
  hasOlderMessages: boolean,
): { before: Map<string, T[]>; after: T[] } {
  const before = new Map<string, T[]>();
  const after: T[] = [];
  for (const event of events) {
    const next = messages.findIndex((m) => time(m.createdAt) >= time(event.createdAt));
    if (next === -1) {
      after.push(event);
    } else if (next > 0 || !hasOlderMessages) {
      const id = messages[next].id;
      before.set(id, [...(before.get(id) ?? []), event]);
    }
  }
  return { before, after };
}

/** Junta marcos e anotações na ordem do tempo. */
export function byTime<T extends { createdAt: string }>(items: T[]): T[] {
  return [...items].sort((a, b) => time(a.createdAt) - time(b.createdAt));
}

/** "Ana encaminhou para Bruno". */
export function eventText(event: ConversationEvent): string {
  const name = event.actorName || t("event.system");
  const detail = event.detail ?? "";
  switch (event.type) {
    case "TICKET_OPENED":
      return t("event.ticketOpened", { detail });
    case "STARTED":
      return t("event.started", { name });
    case "ACCEPTED":
      return t("event.accepted", { name });
    case "ASSIGNED":
      return t("event.assigned", { name, detail });
    case "UNASSIGNED":
      return t("event.unassigned", { name });
    case "RETURNED_TO_ASSISTANT":
      return t("event.returned", { name });
    case "SECTOR_CHANGED":
      return t("event.sector", { name, detail });
    case "SNOOZED":
      return t("event.snoozed", { name, detail });
    case "SET_PENDING":
      return t("event.pending", { name });
    case "MARKED_UNREAD":
      return t("event.unread", { name });
    case "RESOLVED":
      return detail ? t("event.resolvedReason", { name, detail }) : t("event.resolved", { name });
    case "DEADLINE_ATTENTION":
      return t("event.deadlineAttention", { detail });
    case "DEADLINE_CRITICAL":
      return t("event.deadlineCritical", { detail });
    case "MESSAGE_SCHEDULED":
      return t("event.scheduled", { name, detail });
    case "SCHEDULE_CANCELED":
      return t("event.scheduleCanceled", { name, detail });
    case "AI_RESTARTED":
      return t("event.aiRestarted", { name });
    case "FLOW_STARTED":
      return t("event.flowStarted", { name, detail });
    case "FLOW_FINISHED":
      return t("event.flowFinished", { detail });
    case "FLOW_STOPPED":
      // Com autor: alguém parou. Sem autor: o cliente respondeu ou um passo falhou (motivo no detalhe).
      return event.actorName
        ? t("event.flowStoppedBy", { name, detail })
        : t("event.flowStopped", { detail });
    case "SCHEDULE_FAILED":
      return t("event.scheduleFailed", { detail });
    default:
      // Tipo criado numa versão mais nova do servidor.
      return t("event.other", { name });
  }
}
