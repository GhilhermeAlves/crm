import { t } from "@/i18n";
import type { ConversationEvent, Message } from "../types/omnichannel.types";
import { parseServerDate } from "./messageDates";

const time = (value: string) => parseServerDate(value).getTime();

/**
 * Encaixa os marcos entre as mensagens. Com mensagens antigas ainda não carregadas,
 * os marcos anteriores à primeira da tela ficam de fora (apareceriam fora do lugar).
 */
export function placeEvents(
  messages: Message[],
  events: ConversationEvent[],
  hasOlderMessages: boolean,
): { before: Map<string, ConversationEvent[]>; after: ConversationEvent[] } {
  const before = new Map<string, ConversationEvent[]>();
  const after: ConversationEvent[] = [];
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

/** "Ana encaminhou para Bruno". */
export function eventText(event: ConversationEvent): string {
  const name = event.actorName || t("event.system");
  const detail = event.detail ?? "";
  switch (event.type) {
    case "TICKET_OPENED":
      return t("event.ticketOpened", { detail });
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
    default:
      // Tipo criado numa versão mais nova do servidor.
      return t("event.other", { name });
  }
}
