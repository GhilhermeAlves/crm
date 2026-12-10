import type { ReactNode } from "react";
import { t } from "@/i18n";
import { Badge } from "@/components/ui/badge";
import { useConversationTickets, useNow } from "../../hooks/useOmnichannel";
import type { ConversationDetail, Ticket } from "../../types/omnichannel.types";
import { formatEventDate } from "../../utils/messageDates";
import { slaStatus } from "../../utils/sla";
import { isSnoozed } from "../../utils/snooze";
import { SlaBadge } from "../inbox/SlaBadge";
import { PanelState } from "./PanelState";

const CRITICAL = 2;

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div>
      <dt className="text-xs text-muted-foreground">{label}</dt>
      <dd className="break-words">{children}</dd>
    </div>
  );
}

function TicketCard({ ticket }: { ticket: Ticket }) {
  const late = ticket.firstLevel >= CRITICAL || ticket.resolutionLevel >= CRITICAL;
  return (
    <li className="space-y-1 rounded-md border p-3 text-sm">
      <p className="flex items-center justify-between gap-2 font-medium">
        {t("panel.protocol.number", { number: ticket.number })}
        {late && <Badge variant="destructive">{t("panel.protocol.late")}</Badge>}
      </p>
      <p className="text-xs text-muted-foreground">
        {t("panel.protocol.opened", { date: formatEventDate(ticket.openedAt) })}
      </p>
      {ticket.closedAt && (
        <p className="text-xs text-muted-foreground">
          {t("panel.protocol.closed", {
            date: formatEventDate(ticket.closedAt),
            name: ticket.closedByName ?? t("event.system"),
          })}
        </p>
      )}
      {ticket.closeReason && <p>{ticket.closeReason}</p>}
      {ticket.closeNote && (
        <p className="whitespace-pre-wrap break-words text-muted-foreground">{ticket.closeNote}</p>
      )}
    </li>
  );
}

/** Protocolo em andamento e os anteriores desta conversa. */
export function ProtocolTab({ conversation }: { conversation: ConversationDetail }) {
  const now = useNow();
  const tickets = useConversationTickets(conversation.id);
  const current = tickets.data?.find((ticket) => !ticket.closedAt);
  const previous = tickets.data?.filter((ticket) => ticket.closedAt) ?? [];
  const deadline = slaStatus(conversation.sla, now);
  const openState = isSnoozed(conversation.snoozedUntil, now)
    ? t("conv.state.snoozed")
    : t("conv.state.open");

  return (
    <div className="space-y-6">
      <dl className="space-y-2 text-sm">
        <Field label={t("panel.protocol.state")}>
          {conversation.status === "CLOSED" ? t("conv.state.closed") : openState}
        </Field>
        <Field label={t("panel.protocol.sector")}>
          {conversation.queueName ?? t("sector.default")}
        </Field>
        <Field label={t("panel.protocol.owner")}>
          {conversation.assigneeName ?? t("conv.owner.none")}
        </Field>
        {current && (
          <Field label={t("panel.protocol.current")}>
            {t("panel.protocol.number", { number: current.number })} ·{" "}
            {formatEventDate(current.openedAt)}
          </Field>
        )}
        {current?.firstRespondedAt && (
          <Field label={t("panel.protocol.firstResponse")}>
            {formatEventDate(current.firstRespondedAt)}
          </Field>
        )}
        {deadline && (
          <Field label={t("panel.protocol.deadline")}>
            <SlaBadge status={deadline} />
          </Field>
        )}
      </dl>
      <section aria-label={t("panel.protocol.previous")} className="space-y-3">
        <h3 className="text-sm font-semibold">{t("panel.protocol.previous")}</h3>
        <PanelState query={tickets}>
          {previous.length === 0 ? (
            <p className="text-sm text-muted-foreground">{t("panel.protocol.noPrevious")}</p>
          ) : (
            <ul className="space-y-2">
              {previous.map((ticket) => (
                <TicketCard key={ticket.id} ticket={ticket} />
              ))}
            </ul>
          )}
        </PanelState>
      </section>
    </div>
  );
}
