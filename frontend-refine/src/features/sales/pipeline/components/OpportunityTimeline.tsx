"use client";

import { t } from "@/i18n";
import { Skeleton } from "@/components/ui/skeleton";
import { useOpportunityEvents } from "../hooks/useOpportunities";
import { eventText } from "../utils/events";

const dateTime = new Intl.DateTimeFormat("pt-BR", { dateStyle: "short", timeStyle: "short" });

/** Tudo o que mudou na oportunidade, do mais novo para o mais antigo. */
export function OpportunityTimeline({ companyId, id }: { companyId: string | null; id: string }) {
  const { data: events, isError } = useOpportunityEvents(companyId, id);
  if (isError) {
    return (
      <p role="alert" className="text-sm text-muted-foreground">
        {t("funnel.history.error")}
      </p>
    );
  }
  if (!events) return <Skeleton className="h-24 w-full" />;
  if (events.length === 0) {
    return <p className="text-sm text-muted-foreground">{t("funnel.history.empty")}</p>;
  }
  return (
    <ol className="space-y-3 border-l pl-4">
      {events.map((event) => (
        <li key={event.id} className="text-sm">
          <p>{eventText(event)}</p>
          {event.note && (
            <p className="whitespace-pre-wrap break-words text-muted-foreground">{event.note}</p>
          )}
          <p className="text-xs text-muted-foreground">
            {dateTime.format(new Date(event.createdAt))}
            {event.actorName && ` · ${event.actorName}`}
          </p>
        </li>
      ))}
    </ol>
  );
}
