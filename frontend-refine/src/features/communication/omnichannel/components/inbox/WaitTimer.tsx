import { t } from "@/i18n";
import { Timer } from "lucide-react";
import { cn } from "@/lib/utils";
import { formatWait, minutesSince, WAIT_WARNING_MINUTES } from "../../utils/inbox";

type Props = {
  since: string;
  now: Date;
  className?: string;
};

/** Tempo de espera do contato: verde até 5 min, laranja depois. */
export function WaitTimer({ since, now, className }: Props) {
  const minutes = minutesSince(since, now);
  const late = minutes > WAIT_WARNING_MINUTES;
  return (
    <span
      className={cn(
        "inline-flex shrink-0 items-center gap-1 rounded-full px-1.5 py-0.5 text-[11px] font-medium tabular-nums",
        late
          ? "bg-orange-100 text-orange-700 dark:bg-orange-500/15 dark:text-orange-400"
          : "bg-emerald-100 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-400",
        className,
      )}
      data-late={late}
      title={t("inbox.waiting", { time: formatWait(minutes) })}
    >
      <Timer className="h-3 w-3" aria-hidden />
      {formatWait(minutes)}
    </span>
  );
}
