import { t, type TextKey } from "@/i18n";
import { formatCurrency } from "../schemas/pipeline.schema";
import type { OpportunityEvent } from "../types/pipeline.types";

const CHANGES: Partial<Record<OpportunityEvent["type"], TextKey>> = {
  TITLE: "funnel.event.title",
  VALUE: "funnel.event.value",
  ASSIGNEE: "funnel.event.assignee",
  CLOSE_DATE: "funnel.event.closeDate",
};

function format(type: OpportunityEvent["type"], value: string | null): string {
  if (!value) return t("funnel.event.nothing");
  if (type === "VALUE") return formatCurrency(Number(value));
  if (type === "CLOSE_DATE") return value.split("-").reverse().join("/");
  return value;
}

/** Frase que descreve a mudança. */
export function eventText(event: OpportunityEvent): string {
  const { type, from, to } = event;
  switch (type) {
    case "CREATED":
      return t("funnel.event.created", { stage: to ?? "" });
    case "STAGE":
      return t("funnel.event.stage", { from: from ?? "", to: to ?? "" });
    case "ITEM":
      if (!from) return t("funnel.event.itemAdded", { item: to ?? "" });
      if (!to) return t("funnel.event.itemRemoved", { item: from });
      return t("funnel.event.itemChanged", { from, to });
    case "STEP":
      return to
        ? t("funnel.event.stepDone", { step: to })
        : t("funnel.event.stepUndone", { step: from ?? "" });
    case "WON":
      return t("funnel.event.won");
    case "LOST":
      return t("funnel.event.lost");
    case "REOPENED":
      return t("funnel.event.reopened", { stage: to ?? "" });
    default:
      return t(CHANGES[type] as TextKey, { from: format(type, from), to: format(type, to) });
  }
}
