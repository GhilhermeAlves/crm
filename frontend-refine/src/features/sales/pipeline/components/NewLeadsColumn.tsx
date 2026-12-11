"use client";

import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { leadSourceLabels } from "@/features/sales/leads/schemas/lead.schema";
import type { NewLead, NewLeads } from "../types/pipeline.types";

type Props = {
  data: NewLeads;
  onConvert?: (lead: NewLead) => void;
  onDiscard?: (lead: NewLead) => void;
};

const dateTime = new Intl.DateTimeFormat("pt-BR", { dateStyle: "short", timeStyle: "short" });

export const leadName = (lead: NewLead): string =>
  lead.contactName ?? lead.phone ?? t("funnel.leads.noName");

/** Leads que ainda não viraram oportunidade. */
export function NewLeadsColumn({ data, onConvert, onDiscard }: Props) {
  return (
    <section
      aria-label={t("funnel.leads.title")}
      className="flex max-h-[70vh] w-72 shrink-0 flex-col rounded-lg border border-dashed bg-muted/40"
    >
      <header className="flex items-center justify-between border-b px-3 py-2">
        <div className="min-w-0 space-y-0.5">
          <p className="truncate text-sm font-semibold">{t("funnel.leads.title")}</p>
          <p className="text-xs text-muted-foreground">{t("funnel.leads.subtitle")}</p>
        </div>
        <p className="text-xs tabular-nums text-muted-foreground">{data.total}</p>
      </header>
      <ul className="flex flex-1 flex-col gap-2 overflow-y-auto p-2">
        {data.leads.length === 0 && (
          <li className="py-4 text-center text-xs text-muted-foreground">
            {t("funnel.leads.empty")}
          </li>
        )}
        {data.leads.map((lead) => (
          <li key={lead.id} className="space-y-1 rounded-md border bg-card p-3">
            <p className="truncate text-sm font-medium">{leadName(lead)}</p>
            {lead.contactName && lead.phone && (
              <p className="text-xs text-muted-foreground">{lead.phone}</p>
            )}
            <p className="text-xs text-muted-foreground">
              {lead.channelName ?? leadSourceLabels[lead.source]}
              {` · ${dateTime.format(new Date(lead.createdAt))}`}
            </p>
            {lead.assigneeName && (
              <p className="truncate text-xs text-muted-foreground">{lead.assigneeName}</p>
            )}
            {lead.notes && (
              <p className="line-clamp-3 whitespace-pre-wrap break-words text-xs">{lead.notes}</p>
            )}
            {(onConvert || onDiscard) && (
              <div className="flex flex-wrap gap-1 pt-1">
                {onConvert && (
                  <Button size="sm" className="h-7 text-xs" onClick={() => onConvert(lead)}>
                    {t("funnel.leads.convert")}
                  </Button>
                )}
                {onDiscard && (
                  <Button
                    variant="ghost"
                    size="sm"
                    className="h-7 text-xs"
                    onClick={() => onDiscard(lead)}
                  >
                    {t("funnel.leads.discard")}
                  </Button>
                )}
              </div>
            )}
          </li>
        ))}
      </ul>
    </section>
  );
}
