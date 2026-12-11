import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import type { MonitorSummary } from "../../types/omnichannel.types";
import { formatWait, minutesSince } from "../../utils/inbox";

const average = (seconds: number | null): string =>
  seconds === null ? "—" : formatWait(Math.round(seconds / 60));

export function LiveSummary({ summary, now }: { summary: MonitorSummary; now: Date }) {
  const items: { label: string; value: string | number; alert?: boolean }[] = [
    { label: t("live.overdue"), value: summary.overdue, alert: summary.overdue > 0 },
    { label: t("inbox.tab.pending"), value: summary.waiting },
    { label: t("live.windowClosing"), value: summary.windowClosing },
    { label: t("live.customerWaiting"), value: summary.customerWaiting },
    { label: t("live.answered"), value: summary.answered },
    {
      label: t("live.longestWait"),
      value: summary.longestWaitSince
        ? formatWait(minutesSince(summary.longestWaitSince, now))
        : "—",
    },
    { label: t("live.online"), value: summary.online },
    { label: t("live.paused"), value: summary.paused },
    { label: t("live.resolvedToday"), value: summary.resolvedToday },
    { label: t("live.averageWait"), value: average(summary.averageWaitSeconds) },
    { label: t("live.averageHandle"), value: average(summary.averageHandleSeconds) },
    { label: t("live.messagesLastHour"), value: summary.messagesLastHour },
  ];
  return (
    <dl className="grid grid-cols-2 gap-2 sm:grid-cols-3 lg:grid-cols-6">
      {items.map((item) => (
        <div key={item.label} className="flex flex-col rounded-lg border bg-card p-3">
          <dt className="order-2 text-xs text-muted-foreground">{item.label}</dt>
          <dd
            className={cn("text-xl font-semibold tabular-nums", item.alert && "text-destructive")}
          >
            {item.value}
          </dd>
        </div>
      ))}
    </dl>
  );
}
