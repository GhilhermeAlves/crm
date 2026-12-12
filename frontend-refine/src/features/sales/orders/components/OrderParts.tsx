import { cn } from "@/lib/utils";
import { STATUS_COLOR, STATUS_LABEL, type OrderStatus } from "../types";

export function StatusBadge({ status }: { status: OrderStatus }) {
  return (
    <span className="inline-flex items-center gap-1.5 rounded-full border px-2 py-0.5 text-xs font-normal">
      <span className={cn("h-2 w-2 rounded-full", STATUS_COLOR[status])} />
      {STATUS_LABEL[status]}
    </span>
  );
}

/** "hoje 14:05", "ontem 09:10" ou "03/12 18:00". */
export function when(iso: string, now = new Date()): string {
  const d = new Date(iso);
  const time = d.toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" });
  const day = (x: Date) => x.toDateString();
  const yesterday = new Date(now.getTime() - 86_400_000);
  if (day(d) === day(now)) return `hoje ${time}`;
  if (day(d) === day(yesterday)) return `ontem ${time}`;
  return `${d.toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit" })} ${time}`;
}
