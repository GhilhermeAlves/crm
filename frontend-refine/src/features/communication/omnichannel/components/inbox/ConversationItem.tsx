import { t } from "@/i18n";
import {
  AlarmClock,
  AlertCircle,
  Check,
  CheckCheck,
  Clock3,
  Instagram,
  MessageCircle,
  Pin,
  PinOff,
  UserCheck,
  Users,
  UserX,
} from "lucide-react";
import { cn } from "@/lib/utils";
import { Avatar, AvatarFallback, AvatarImage } from "@/components/ui/avatar";
import { Button } from "@/components/ui/button";
import {
  MESSAGE_STATUS_LABELS,
  type ChannelType,
  type Conversation,
  type MessageStatus,
} from "../../types/omnichannel.types";
import {
  conversationTitle,
  DEFAULT_QUEUE_NAME,
  formatRelativeTime,
  initials,
  waitingSince,
} from "../../utils/inbox";
import { formatSnooze, isSnoozed } from "../../utils/snooze";
import { slaStatus } from "../../utils/sla";
import { SlaBadge } from "./SlaBadge";
import { WaitTimer } from "./WaitTimer";

type Props = {
  conversation: Conversation;
  active: boolean;
  now: Date;
  /** Tipo do canal da conversa (ícone do rodapé). */
  channelType?: ChannelType;
  onSelect: (conversation: Conversation) => void;
  /** Sem ele, a opção de ignorar não aparece (usuário sem permissão). */
  onIgnore?: (conversation: Conversation) => void;
  /** Sem ele, o botão Aceitar não aparece (sem permissão). */
  onAccept?: (conversation: Conversation) => void;
  /** Sem ele, o botão de fixar não aparece. */
  onTogglePin?: (conversation: Conversation) => void;
};

/** Ícone da situação da última mensagem enviada, como no WhatsApp. */
function LastStatus({ status }: { status: MessageStatus }) {
  const label = MESSAGE_STATUS_LABELS[status];
  if (status === "FAILED") {
    return <AlertCircle className="h-3.5 w-3.5 shrink-0 text-destructive" aria-label={label} />;
  }
  if (status === "READ") {
    return <CheckCheck className="h-3.5 w-3.5 shrink-0 text-sky-500" aria-label={label} />;
  }
  if (status === "DELIVERED") {
    return <CheckCheck className="h-3.5 w-3.5 shrink-0 text-muted-foreground" aria-label={label} />;
  }
  if (status === "SENT") {
    return <Check className="h-3.5 w-3.5 shrink-0 text-muted-foreground" aria-label={label} />;
  }
  return <Clock3 className="h-3.5 w-3.5 shrink-0 text-muted-foreground" aria-label={label} />;
}

export function ConversationItem({
  conversation: c,
  active,
  now,
  channelType,
  onSelect,
  onIgnore,
  onAccept,
  onTogglePin,
}: Props) {
  const title = conversationTitle(c);
  const unread = c.unreadCount > 0;
  const since = waitingSince(c);
  const sla = slaStatus(c.sla, now);
  const canAccept = !!onAccept && !c.assigneeId && c.status !== "CLOSED";
  const ChannelIcon = channelType === "INSTAGRAM" ? Instagram : MessageCircle;
  return (
    <div className="group relative">
      <button
        type="button"
        onClick={() => onSelect(c)}
        aria-current={active ? "true" : undefined}
        className={cn(
          "flex w-full items-start gap-3 px-3 py-3 text-left transition-colors hover:bg-accent/60 focus-visible:bg-accent focus-visible:outline-none",
          active &&
            "relative bg-accent before:absolute before:inset-y-2 before:left-0 before:w-[3px] before:rounded-full before:bg-primary before:content-['']",
        )}
      >
        <Avatar className="h-10 w-10 shrink-0">
          {c.contactAvatarUrl && <AvatarImage src={c.contactAvatarUrl} alt="" />}
          <AvatarFallback className="bg-primary/10 text-sm font-semibold text-primary">
            {c.isGroup ? (
              <Users className="h-4 w-4" aria-label={t("conv.group")} />
            ) : (
              initials(title)
            )}
          </AvatarFallback>
        </Avatar>
        <div className="min-w-0 flex-1">
          <div className="flex items-center justify-between gap-2">
            <span className="flex min-w-0 items-center gap-1">
              <span className={cn("truncate text-sm", unread ? "font-semibold" : "font-medium")}>
                {title}
              </span>
              {c.pinned && (
                <Pin className="h-3 w-3 shrink-0 text-primary" aria-label={t("inbox.pinned")} />
              )}
            </span>
            {c.lastMessageAt && (
              <time
                dateTime={c.lastMessageAt}
                className={cn(
                  "shrink-0 text-xs",
                  // O botão de ignorar aparece neste canto ao passar o mouse.
                  (onIgnore || onTogglePin) && "transition-opacity group-hover:opacity-0",
                  unread ? "font-medium text-primary" : "text-muted-foreground",
                )}
              >
                {formatRelativeTime(c.lastMessageAt, now)}
              </time>
            )}
          </div>
          <div className="mt-0.5 flex items-center gap-2">
            {c.lastMessageDirection === "OUTBOUND" && c.lastMessageStatus && (
              <LastStatus status={c.lastMessageStatus} />
            )}
            <p className="min-w-0 flex-1 truncate text-sm text-muted-foreground">
              {c.lastMessage ?? t("inbox.noMessages")}
            </p>
            {sla ? <SlaBadge status={sla} /> : since && <WaitTimer since={since} now={now} />}
            {unread && (
              <span
                className="shrink-0 rounded-full bg-primary px-1.5 py-0.5 text-[11px] font-semibold leading-none text-primary-foreground"
                aria-label={t("inbox.unread", { n: c.unreadCount })}
              >
                {c.unreadCount}
              </span>
            )}
          </div>
          <div
            className={cn(
              "mt-1 flex items-center gap-1 text-[11px] text-muted-foreground",
              canAccept && "pr-16",
            )}
          >
            <ChannelIcon className="h-3 w-3 shrink-0" aria-hidden />
            <span className="truncate">
              {[c.channelName, c.queueName || DEFAULT_QUEUE_NAME].filter(Boolean).join(" · ")}
            </span>
            {c.snoozedUntil && isSnoozed(c.snoozedUntil, now) && (
              <span className="flex shrink-0 items-center gap-0.5">
                <AlarmClock className="h-3 w-3" aria-hidden />
                {t("inbox.snoozedUntil", { time: formatSnooze(c.snoozedUntil, now) })}
              </span>
            )}
          </div>
        </div>
      </button>
      {canAccept && (
        <Button
          type="button"
          size="sm"
          className="absolute bottom-2 right-2 h-6 gap-1 px-2 text-[11px]"
          aria-label={t("conv.acceptOf", { name: title })}
          onClick={() => onAccept(c)}
        >
          <UserCheck className="h-3 w-3" />
          {t("conv.accept")}
        </Button>
      )}
      {onTogglePin && (
        <Button
          variant="ghost"
          size="icon"
          className={cn(
            "absolute top-1 h-7 w-7 text-muted-foreground opacity-0 transition-opacity hover:text-primary focus-visible:opacity-100 group-hover:opacity-100",
            onIgnore ? "right-8" : "right-1",
          )}
          aria-label={c.pinned ? t("inbox.unpin") : t("inbox.pin")}
          title={c.pinned ? t("inbox.unpin") : t("inbox.pin")}
          onClick={() => onTogglePin(c)}
        >
          {c.pinned ? <PinOff className="h-4 w-4" /> : <Pin className="h-4 w-4" />}
        </Button>
      )}
      {onIgnore && (
        <Button
          variant="ghost"
          size="icon"
          className="absolute right-1 top-1 h-7 w-7 text-muted-foreground opacity-0 transition-opacity hover:text-destructive focus-visible:opacity-100 group-hover:opacity-100"
          aria-label={t("conv.ignore")}
          title={t("conv.ignore")}
          onClick={() => onIgnore(c)}
        >
          <UserX className="h-4 w-4" />
        </Button>
      )}
    </div>
  );
}
