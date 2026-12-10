import { CalendarClock, Trash2 } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { useChangeScheduled, useScheduledMessages } from "../../hooks/useOmnichannel";
import { formatEventDate } from "../../utils/messageDates";
import { RECURRENCE_LABELS } from "../../utils/schedule";

type Props = { conversationId: string; canSend: boolean };

/** Mensagens programadas da conversa, recolhidas acima do campo de mensagem. */
export function ScheduledList({ conversationId, canSend }: Props) {
  const { data: items = [] } = useScheduledMessages(conversationId);
  const change = useChangeScheduled(conversationId);
  if (items.length === 0) return null;
  return (
    <details className="border-t px-4 py-1.5 text-sm" open={items.some((m) => m.failed)}>
      <summary className="cursor-pointer text-xs font-medium text-muted-foreground">
        {t("schedule.count", { n: items.length })}
      </summary>
      <ul className="max-h-40 divide-y overflow-y-auto">
        {items.map((m) => (
          <li key={m.id} className="flex items-center gap-2 py-1.5">
            <CalendarClock className="h-4 w-4 shrink-0 text-muted-foreground" aria-hidden />
            <div className="min-w-0 flex-1">
              <p className="truncate">{m.body}</p>
              <p
                className={m.failed ? "text-xs text-destructive" : "text-xs text-muted-foreground"}
              >
                {m.failed
                  ? t("schedule.failed", { reason: m.lastError ?? "" })
                  : [
                      m.nextRunAt && formatEventDate(m.nextRunAt),
                      RECURRENCE_LABELS[m.recurrence],
                      m.createdByName,
                      m.lastError && t("schedule.lastFailed", { reason: m.lastError }),
                    ]
                      .filter(Boolean)
                      .join(" · ")}
              </p>
            </div>
            {canSend && (
              <Button
                type="button"
                variant="ghost"
                size="icon"
                className="h-7 w-7 shrink-0 hover:text-destructive"
                aria-label={t(m.failed ? "schedule.dismiss" : "schedule.cancel")}
                disabled={change.isPending}
                onClick={() => change.mutate({ type: "cancel", id: m.id })}
              >
                <Trash2 className="h-4 w-4" />
              </Button>
            )}
          </li>
        ))}
      </ul>
    </details>
  );
}
