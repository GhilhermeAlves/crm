"use client";

import { Clock } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { leadSourceLabels } from "@/features/sales/leads/schemas/lead.schema";
import type { NewLead, NewLeads } from "../types/pipeline.types";
import { PersonAvatar } from "./PersonAvatar";

type Props = {
  data: NewLeads;
  onConvert?: (lead: NewLead) => void;
  onDiscard?: (lead: NewLead) => void;
};

/** Há quanto tempo o lead espera: "15 min", "3 h", "2 d". */
export function waitingFor(createdAt: string, now = Date.now()): string {
  const minutes = Math.max(0, Math.floor((now - new Date(createdAt).getTime()) / 60_000));
  if (minutes < 60) return `${minutes} min`;
  if (minutes < 1440) return `${Math.floor(minutes / 60)} h`;
  return `${Math.floor(minutes / 1440)} d`;
}

export const leadName = (lead: NewLead): string =>
  lead.contactName ?? lead.phone ?? t("funnel.leads.noName");

/** Leads que ainda não viraram oportunidade. */
export function NewLeadsColumn({ data, onConvert, onDiscard }: Props) {
  return (
    <section
      aria-label={t("funnel.leads.title")}
      className="flex h-full min-w-[13rem] flex-1 basis-0 flex-col rounded-xl border border-dashed bg-muted/40"
    >
      <header className="flex items-center justify-between rounded-t-xl border-t-[3px] border-t-muted-foreground/30 px-2.5 pb-1.5 pt-1.5">
        <div className="min-w-0 space-y-0.5">
          <p className="truncate text-xs font-semibold">{t("funnel.leads.title")}</p>
          <p className="text-[11px] text-muted-foreground">{t("funnel.leads.subtitle")}</p>
        </div>
        <p className="text-xs tabular-nums text-muted-foreground">{data.total}</p>
      </header>
      <ul className="flex min-h-0 flex-1 flex-col gap-1.5 overflow-y-auto p-1.5">
        {data.leads.length === 0 && (
          <li className="py-4 text-center text-xs text-muted-foreground">
            {t("funnel.leads.empty")}
          </li>
        )}
        {data.leads.map((lead) => (
          <li
            key={lead.id}
            className="space-y-0.5 rounded-lg border bg-card px-2 py-1.5 text-[11px] shadow-sm"
          >
            <div className="flex items-start gap-2">
              <PersonAvatar
                name={lead.contactName ?? lead.phone}
                src={lead.avatarUrl}
                className="h-6 w-6 text-[10px]"
              />
              <div className="min-w-0 flex-1">
                <p className="truncate text-xs font-semibold">{leadName(lead)}</p>
                {lead.contactName && lead.phone && (
                  <p className="text-xs text-muted-foreground">{lead.phone}</p>
                )}
              </div>
            </div>
            {(lead.lastMessage ?? lead.notes) && (
              <p className="line-clamp-1 whitespace-pre-wrap break-words text-xs italic text-muted-foreground">
                “{lead.lastMessage ?? lead.notes}”
              </p>
            )}
            <p className="flex items-center gap-1 text-xs text-muted-foreground">
              <Clock className="h-3 w-3" />
              {t("funnel.leads.waiting", { age: waitingFor(lead.lastMessageAt ?? lead.createdAt) })}
              <span className="truncate">
                {` · ${lead.channelName ?? leadSourceLabels[lead.source]}`}
              </span>
            </p>
            {lead.assigneeName && (
              <p className="truncate text-xs text-muted-foreground">
                {t("funnel.leads.attendedBy", { name: lead.assigneeName })}
              </p>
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
