"use client";

import { useState, type ReactNode } from "react";
import Link from "next/link";
import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import { SlaBadge } from "../inbox/SlaBadge";
import { WaitTimer } from "../inbox/WaitTimer";
import type { Conversation, MonitorBoard, PresenceState } from "../../types/omnichannel.types";
import { conversationTitle, DEFAULT_QUEUE_NAME } from "../../utils/inbox";
import { slaStatus } from "../../utils/sla";
import { windowStatus } from "../../utils/window";

const PRESENCE: Record<PresenceState, { label: string; dot: string }> = {
  ONLINE: { label: t("live.presence.online"), dot: "bg-emerald-500" },
  PAUSED: { label: t("live.presence.paused"), dot: "bg-orange-400" },
  OFFLINE: { label: t("live.presence.offline"), dot: "bg-muted-foreground/40" },
};

type Props = {
  board: MonitorBoard;
  now: Date;
  canAssign: boolean;
  onAssign: (conversationId: string, userId: string) => void;
};

/** Fila e uma coluna por pessoa. Encaminha arrastando o cartão ou pela lista dentro dele. */
export function LiveBoard({ board, now, canAssign, onAssign }: Props) {
  const [showAll, setShowAll] = useState(false);
  const idle = board.agents.filter(
    (agent) => agent.presence === "OFFLINE" && agent.conversations.length === 0,
  );
  const columns = showAll ? board.agents : board.agents.filter((agent) => !idle.includes(agent));

  const card = (conversation: Conversation) => {
    const sla = slaStatus(conversation.sla, now);
    const window = windowStatus(conversation.window, now);
    const title = conversationTitle(conversation);
    return (
      <li
        key={conversation.id}
        draggable={canAssign}
        onDragStart={(e) => e.dataTransfer.setData("text/plain", conversation.id)}
        className={cn("space-y-2 rounded-md border bg-card p-2.5", canAssign && "cursor-grab")}
      >
        <div className="flex items-start justify-between gap-2">
          <Link
            href={`/inbox?conversation=${conversation.id}`}
            draggable={false}
            className="min-w-0 truncate text-sm font-medium hover:underline"
          >
            {title}
          </Link>
          {conversation.waitingSince && <WaitTimer since={conversation.waitingSince} now={now} />}
        </div>
        <p className="truncate text-xs text-muted-foreground">
          {conversation.queueName ?? DEFAULT_QUEUE_NAME}
          {conversation.channelName && ` · ${conversation.channelName}`}
        </p>
        {sla && <SlaBadge status={sla} />}
        {window?.state === "closing" && (
          <p className="text-xs text-orange-600 dark:text-orange-400">{window.text}</p>
        )}
        {canAssign && (
          <select
            aria-label={t("live.forward", { name: title })}
            className="h-7 w-full rounded border border-input bg-background px-1 text-xs"
            value=""
            onChange={(e) => onAssign(conversation.id, e.target.value)}
          >
            <option value="" disabled>
              {t("live.forwardTo")}
            </option>
            {board.agents
              .filter((agent) => agent.userId !== conversation.assigneeId)
              .map((agent) => (
                <option key={agent.userId} value={agent.userId}>
                  {agent.name}
                </option>
              ))}
          </select>
        )}
      </li>
    );
  };

  return (
    <div className="space-y-3">
      <div className="flex gap-3 overflow-x-auto pb-2">
        <Column title={t("inbox.tab.pending")} conversations={board.queue} card={card} />
        {columns.map((agent) => (
          <Column
            key={agent.userId}
            title={agent.name ?? t("live.formerAgent")}
            presence={agent.presence}
            conversations={agent.conversations}
            card={card}
            onDropCard={
              canAssign ? (conversationId) => onAssign(conversationId, agent.userId) : undefined
            }
          />
        ))}
      </div>
      {board.truncated && <p className="text-xs text-muted-foreground">{t("live.truncated")}</p>}
      {idle.length > 0 && (
        <button
          type="button"
          className="text-sm text-primary hover:underline"
          onClick={() => setShowAll(!showAll)}
        >
          {showAll ? t("live.hideIdle") : t("live.showIdle", { n: idle.length })}
        </button>
      )}
    </div>
  );
}

function Column({
  title,
  presence,
  conversations,
  card,
  onDropCard,
}: {
  title: string;
  presence?: PresenceState;
  conversations: Conversation[];
  card: (conversation: Conversation) => ReactNode;
  onDropCard?: (conversationId: string) => void;
}) {
  const [over, setOver] = useState(false);
  return (
    <section
      aria-label={title}
      className={cn(
        "flex max-h-[65vh] w-64 shrink-0 flex-col rounded-lg border bg-muted/30",
        over && "ring-2 ring-primary",
      )}
      onDragOver={(e) => {
        if (!onDropCard) return;
        e.preventDefault();
        setOver(true);
      }}
      onDragLeave={() => setOver(false)}
      onDrop={(e) => {
        e.preventDefault();
        setOver(false);
        const id = e.dataTransfer.getData("text/plain");
        // Soltar na própria coluna não muda nada.
        if (id && !conversations.some((c) => c.id === id)) onDropCard?.(id);
      }}
    >
      <header className="flex items-center gap-2 border-b px-3 py-2 text-sm font-semibold">
        {presence && (
          <span
            className={cn("h-2 w-2 shrink-0 rounded-full", PRESENCE[presence].dot)}
            role="img"
            aria-label={PRESENCE[presence].label}
            title={PRESENCE[presence].label}
          />
        )}
        <span className="min-w-0 flex-1 truncate">{title}</span>
        <span className="text-xs font-normal tabular-nums text-muted-foreground">
          {conversations.length}
        </span>
      </header>
      <ul className="flex-1 space-y-2 overflow-y-auto p-2">
        {conversations.length === 0 && (
          <li className="py-6 text-center text-xs text-muted-foreground">{t("live.empty")}</li>
        )}
        {conversations.map(card)}
      </ul>
    </section>
  );
}
