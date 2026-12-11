import Link from "next/link";
import { t } from "@/i18n";
import type { MonitorArrival } from "../../types/omnichannel.types";
import { DEFAULT_QUEUE_NAME } from "../../utils/inbox";
import { parseServerDate } from "../../utils/messageDates";

const time = (value: string): string =>
  parseServerDate(value).toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" });

function situation(arrival: MonitorArrival): string {
  if (arrival.closedAt) return t("live.arrival.closed", { time: time(arrival.closedAt) });
  if (arrival.firstRespondedAt) {
    return t("live.arrival.answered", { time: time(arrival.firstRespondedAt) });
  }
  return t("live.arrival.waiting");
}

/** Protocolos abertos hoje, do mais novo para o mais antigo. */
export function ArrivalsTable({ arrivals }: { arrivals: MonitorArrival[] }) {
  if (arrivals.length === 0) {
    return (
      <p className="py-10 text-center text-sm text-muted-foreground">{t("live.arrival.empty")}</p>
    );
  }
  return (
    <div className="overflow-x-auto rounded-lg border">
      <table className="w-full text-sm">
        <thead className="bg-muted/50 text-left text-xs text-muted-foreground">
          <tr>
            {["time", "ticket", "customer", "channel", "sector", "agent", "situation"].map(
              (column) => (
                <th key={column} className="px-3 py-2 font-medium">
                  {t(`live.column.${column}` as "live.column.time")}
                </th>
              ),
            )}
          </tr>
        </thead>
        <tbody className="divide-y">
          {arrivals.map((arrival) => (
            <tr key={arrival.number}>
              <td className="px-3 py-2 tabular-nums">{time(arrival.openedAt)}</td>
              <td className="px-3 py-2 tabular-nums">{arrival.number}</td>
              <td className="px-3 py-2">
                <Link
                  href={`/inbox?conversation=${arrival.conversationId}`}
                  className="hover:underline"
                >
                  {arrival.contactName ?? arrival.externalPhone}
                </Link>
              </td>
              <td className="px-3 py-2">{arrival.channelName}</td>
              <td className="px-3 py-2">{arrival.queueName ?? DEFAULT_QUEUE_NAME}</td>
              <td className="px-3 py-2">{arrival.assigneeName ?? "—"}</td>
              <td className="px-3 py-2">{situation(arrival)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
