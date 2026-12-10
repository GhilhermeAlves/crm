import { AlarmClockCheck, TriangleAlert } from "lucide-react";
import { cn } from "@/lib/utils";
import type { SlaLevel, SlaStatus } from "../../utils/sla";

const COLORS: Record<SlaLevel, string> = {
  ok: "bg-emerald-100 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-400",
  attention: "bg-orange-100 text-orange-700 dark:bg-orange-500/15 dark:text-orange-400",
  critical: "bg-red-100 text-red-700 dark:bg-red-500/15 dark:text-red-400",
};

/** Prazo da conversa em três níveis; o texto diz o mesmo que a cor. */
export function SlaBadge({ status, className }: { status: SlaStatus; className?: string }) {
  const Icon = status.level === "critical" ? TriangleAlert : AlarmClockCheck;
  return (
    <span
      data-level={status.level}
      className={cn(
        "inline-flex shrink-0 items-center gap-1 whitespace-nowrap rounded-full px-1.5 py-0.5 text-[11px] font-medium tabular-nums",
        COLORS[status.level],
        className,
      )}
    >
      <Icon className="h-3 w-3" aria-hidden />
      {status.text}
    </span>
  );
}
