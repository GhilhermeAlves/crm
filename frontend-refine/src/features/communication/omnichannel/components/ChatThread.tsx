"use client";

import { t } from "@/i18n";
import { Fragment, useEffect, useRef, useState, type FormEvent } from "react";
import { CalendarClock, Clock, Loader2, RotateCcw, Send, Sparkles } from "lucide-react";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { ScrollArea } from "@/components/ui/scroll-area";
import { Badge } from "@/components/ui/badge";
import { EmptyState } from "@/components/common/EmptyState";
import { useSuggestReply, useAiPermissions } from "@/features/automation/ai/hooks/useAi";
import {
  useOmnichannelPermissions,
  useTakeoverConversation,
  useReleaseConversation,
  useConversationFollowUps,
  useCreateFollowUp,
  useCancelFollowUp,
  useAcceptConversation,
  useConversationAction,
  useConversationEvents,
  useRetryMessage,
  useResolveConversation,
  useMoveToQueue,
  useSnoozeConversation,
  useQueues,
} from "../hooks/useOmnichannel";
import {
  FOLLOW_UP_STATUS_LABELS,
  MESSAGE_STATUS_LABELS,
  type ConversationAction,
  type ConversationDetail,
} from "../types/omnichannel.types";
import { FollowUpDialog } from "./FollowUpDialog";
import { ThreadHeader } from "./thread/ThreadHeader";
import { HighlightedText } from "./thread/HighlightedText";
import { ThreadSearch } from "./thread/ThreadSearch";
import { ResolveDialog } from "./thread/ResolveDialog";
import { SnoozeDialog } from "./thread/SnoozeDialog";
import { AcceptBar } from "./thread/AcceptBar";
import { EventMarker } from "./thread/EventMarker";
import { StatusMenu } from "./thread/StatusMenu";
import { TransferMenu } from "./thread/TransferMenu";
import { OriginMarker, OriginTag } from "./thread/OriginMarker";
import { conversationTitle, firstResponseMinutes, isAutomaticOrigin } from "../utils/inbox";
import { formatSnooze, isSnoozed } from "../utils/snooze";
import { placeEvents } from "../utils/timeline";
import { formatDaySeparator, formatMessageTime, messageDayKey } from "../utils/messageDates";

function formatFollowUpDate(value: string): string {
  return new Date(value).toLocaleString("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
}

type Props = {
  detail: ConversationDetail | undefined;
  isLoading: boolean;
  canSend: boolean;
  onSend: (body: string) => void;
  sending: boolean;
  /** Sem ele, a opção de ignorar não aparece (usuário sem permissão). */
  onIgnore?: () => void;
  /** Nome do canal mostrado no cabeçalho. */
  channelName?: string | null;
  /** Pede pelo menos esta quantidade de mensagens recentes (resultado antigo da pesquisa). */
  onNeedMessages?: (count: number) => void;
  /** Mensagem a mostrar ao abrir (veio da busca em todas as conversas). */
  focus?: { messageId: string; term: string } | null;
  /** Mostra ou recolhe o painel do contato. */
  onToggleContact?: () => void;
  /** No celular, volta para a lista. */
  onBack?: () => void;
};

export function ChatThread({
  detail,
  isLoading,
  canSend,
  onSend,
  sending,
  onIgnore,
  channelName,
  onBack,
  onNeedMessages,
  onToggleContact,
  focus,
}: Props) {
  const [body, setBody] = useState("");
  const [followUpDialogOpen, setFollowUpDialogOpen] = useState(false);
  const [snoozeOpen, setSnoozeOpen] = useState(false);
  const [resolveOpen, setResolveOpen] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);
  const [searchTerm, setSearchTerm] = useState("");
  const [focusId, setFocusId] = useState<string | null>(null);
  const bottomRef = useRef<HTMLDivElement>(null);
  const suggestReply = useSuggestReply();
  const { canSuggest } = useAiPermissions();
  const { canTakeover, canUpdate, canFollowUpRead, canFollowUpManage } =
    useOmnichannelPermissions();
  const accept = useAcceptConversation();
  const action = useConversationAction();
  const { data: events = [] } = useConversationEvents(detail ? detail.id : null);
  const retry = useRetryMessage();
  const resolve = useResolveConversation();
  const moveToQueue = useMoveToQueue();
  const snooze = useSnoozeConversation();
  const { data: queues = [] } = useQueues();
  const takeover = useTakeoverConversation();
  const release = useReleaseConversation();
  const followUps = useConversationFollowUps(detail ? detail.id : null);
  const createFollowUp = useCreateFollowUp(detail ? detail.id : null);
  const cancelFollowUp = useCancelFollowUp(detail ? detail.id : null);

  // A página tem tamanho fixo: com conversa longa a quantidade não muda quando
  // chega mensagem nova, então rola pela última mensagem, não pelo total.
  const lastMessageId = detail?.messages.content.at(-1)?.id;
  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [lastMessageId]);

  const closeSearch = () => {
    setSearchOpen(false);
    setSearchTerm("");
    setFocusId(null);
  };
  const conversationId = detail?.id;
  useEffect(() => closeSearch(), [conversationId]);
  // Depois do efeito acima, que limpa a busca ao trocar de conversa.
  useEffect(() => {
    if (!focus) return;
    setSearchTerm(focus.term);
    setFocusId(focus.messageId);
  }, [focus, conversationId]);

  // Rola até o resultado da pesquisa assim que ele estiver carregado.
  const focusLoaded = !!focusId && !!detail?.messages.content.some((m) => m.id === focusId);
  useEffect(() => {
    if (focusId && focusLoaded) {
      document.getElementById(`message-${focusId}`)?.scrollIntoView({ block: "center" });
    }
  }, [focusId, focusLoaded]);

  if (isLoading) {
    return (
      <div className="flex items-center justify-center gap-2 text-muted-foreground">
        <Loader2 className="h-4 w-4 animate-spin" /> {t("conv.loading")}
      </div>
    );
  }

  if (!detail) {
    return <EmptyState title={t("conv.select.title")} description={t("conv.select.text")} />;
  }

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const trimmed = body.trim();
    if (!trimmed) return;
    onSend(trimmed);
    setBody("");
  };

  const humanMode = detail.mode === "HUMAN";
  const handoffPending = takeover.isPending || release.isPending;
  const showFollowUps = !detail.isGroup && (canFollowUpRead || canFollowUpManage);
  const nextFollowUp = followUps.data?.content.find((f) => f.status === "PENDING");
  const resolved = detail.status === "CLOSED";
  // Sem dono, quem pode responder precisa aceitar antes (layout ClickMassa).
  const awaitingAccept = !detail.assigneeId && (canSend || canTakeover);

  const canAssign = canTakeover || canUpdate;
  const run = (next: ConversationAction, onSuccess?: () => void) =>
    action.mutate({ conversationId: detail.id, action: next }, { onSuccess });
  const waiting = !detail.assigneeId && humanMode && !resolved && !isSnoozed(detail.snoozedUntil);
  const timeline = placeEvents(
    detail.messages.content,
    events,
    detail.messages.totalElements > detail.messages.content.length,
  );

  return (
    <div className="flex h-full flex-col">
      <ThreadHeader
        title={conversationTitle(detail)}
        phone={detail.externalPhone}
        avatarUrl={detail.contactAvatarUrl}
        channelName={channelName ?? detail.channelName}
        queueName={detail.queueName}
        queues={queues}
        queueId={detail.queueId}
        onMoveQueue={
          canSend || canUpdate
            ? (queueId) => moveToQueue.mutate({ conversationId: detail.id, queueId })
            : undefined
        }
        contactLinked={!!detail.contactId}
        isGroup={detail.isGroup}
        mode={detail.mode}
        unreadCount={detail.unreadCount}
        firstResponseMinutes={firstResponseMinutes(detail.createdAt, detail.firstResponseAt)}
        showOwner
        hasAssignee={!!detail.assigneeId}
        assigneeName={detail.assigneeName}
        onResolve={canUpdate && !resolved ? () => setResolveOpen(true) : undefined}
        resolvePending={resolve.isPending}
        onSnooze={canUpdate && !resolved ? () => setSnoozeOpen(true) : undefined}
        snoozedLabel={isSnoozed(detail.snoozedUntil) ? formatSnooze(detail.snoozedUntil!) : null}
        modePending={handoffPending}
        onToggleMode={
          canTakeover && !detail.isGroup
            ? () => (humanMode ? release.mutate(detail.id) : takeover.mutate(detail.id))
            : undefined
        }
        onToggleSearch={() => (searchOpen ? closeSearch() : setSearchOpen(true))}
        searchOpen={searchOpen}
        onToggleContact={onToggleContact}
        onIgnore={onIgnore}
        actions={
          <>
            {canAssign && (
              <TransferMenu
                key={detail.id}
                assigneeId={detail.assigneeId}
                pending={action.isPending}
                onAssign={(userId) => run({ type: "assign", userId })}
                onUnassign={() => run({ type: "unassign" })}
              />
            )}
            <StatusMenu
              onMarkUnread={
                // Sai da conversa: aberta, ela voltaria a contar como lida.
                canSend || canUpdate ? () => run({ type: "unread" }, onBack) : undefined
              }
              onSetPending={canAssign && !waiting ? () => run({ type: "pending" }) : undefined}
            />
          </>
        }
        onBack={onBack}
      />

      {searchOpen && (
        <ThreadSearch
          key={detail.id}
          conversationId={detail.id}
          onClose={closeSearch}
          onFocus={(match, term) => {
            setSearchTerm(term);
            setFocusId(match?.id ?? null);
            // Folga de 10 para o resultado aparecer com contexto.
            if (match) onNeedMessages?.(match.position + 10);
          }}
        />
      )}

      {showFollowUps && (
        <div className="flex flex-wrap items-center justify-between gap-2 border-b px-4 py-2">
          <div className="flex flex-wrap items-center gap-2 text-sm">
            <CalendarClock className="h-4 w-4 text-muted-foreground" />
            {nextFollowUp ? (
              <>
                <span className="font-medium">{t("followup.next")}</span>
                <span>{formatFollowUpDate(nextFollowUp.executeAt)}</span>
                <Badge variant="secondary">{FOLLOW_UP_STATUS_LABELS[nextFollowUp.status]}</Badge>
                <span className="max-w-[40ch] truncate text-muted-foreground">
                  {nextFollowUp.actionContent || t("followup.message")}
                </span>
                {canFollowUpManage && (
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    disabled={cancelFollowUp.isPending}
                    onClick={() => cancelFollowUp.mutate(nextFollowUp.id)}
                  >
                    {t("common.cancel")}
                  </Button>
                )}
              </>
            ) : (
              <span className="text-muted-foreground">{t("followup.none")}</span>
            )}
          </div>
          {canFollowUpManage && (
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={humanMode || createFollowUp.isPending}
              title={humanMode ? t("followup.suspended") : undefined}
              onClick={() => setFollowUpDialogOpen(true)}
            >
              <CalendarClock className="h-4 w-4" />
              {t("followup.schedule")}
            </Button>
          )}
        </div>
      )}

      <ScrollArea className="min-h-0 flex-1" type="always">
        <div className="space-y-2 p-4">
          {detail.messages.content.length === 0 && (
            <p className="text-center text-sm text-muted-foreground">{t("conv.noMessages")}</p>
          )}
          {detail.messages.content.map((m, i, all) => {
            const outbound = m.direction === "OUTBOUND";
            const newDay =
              i === 0 || messageDayKey(all[i - 1].createdAt) !== messageDayKey(m.createdAt);
            const automatic = isAutomaticOrigin(m.origin) ? m.origin : null;
            // Marcador no início de cada bloco de mensagens automáticas da mesma origem.
            const startsBlock = !!automatic && (newDay || all[i - 1]?.origin !== automatic);
            return (
              <Fragment key={m.id}>
                {newDay && (
                  <div className="flex justify-center py-2">
                    <span className="rounded-full bg-muted px-3 py-1 text-xs font-medium text-muted-foreground first-letter:uppercase">
                      {formatDaySeparator(m.createdAt)}
                    </span>
                  </div>
                )}
                {timeline.before.get(m.id)?.map((e) => (
                  <EventMarker key={e.id} event={e} />
                ))}
                {automatic && startsBlock && <OriginMarker origin={automatic} at={m.createdAt} />}
                <div
                  id={`message-${m.id}`}
                  className={cn("flex", outbound ? "justify-end" : "justify-start")}
                >
                  <div
                    className={cn(
                      "max-w-[75%] rounded-2xl px-4 py-2 text-sm shadow-sm",
                      outbound ? "bg-primary text-primary-foreground" : "bg-muted",
                      focusId === m.id && "ring-2 ring-yellow-400 ring-offset-2",
                    )}
                  >
                    {(automatic || (m.origin === "AGENT" && m.senderName)) && (
                      <div className="mb-1 flex items-center gap-1.5">
                        {automatic && <OriginTag origin={automatic} />}
                        {m.senderName && (
                          <span
                            className={cn(
                              "text-[11px] font-medium",
                              outbound ? "text-primary-foreground/80" : "text-muted-foreground",
                            )}
                          >
                            {m.senderName}
                          </span>
                        )}
                      </div>
                    )}
                    <p className="whitespace-pre-wrap break-words">
                      <HighlightedText text={m.body} term={searchTerm} />
                    </p>
                    <div
                      className={cn(
                        "mt-1 flex items-center gap-2 text-[11px]",
                        outbound ? "text-primary-foreground/70" : "text-muted-foreground",
                      )}
                    >
                      <time dateTime={m.createdAt}>{formatMessageTime(m.createdAt)}</time>
                      <span className="inline-flex items-center gap-1">
                        • {m.status === "PENDING" && <Clock className="h-3 w-3" aria-hidden />}
                        {MESSAGE_STATUS_LABELS[m.status]}
                      </span>
                      {m.status === "FAILED" && m.providerError && <span>• {m.providerError}</span>}
                    </div>
                    {outbound && m.status === "FAILED" && canSend && (
                      <Button
                        type="button"
                        variant="secondary"
                        size="sm"
                        className="mt-2 h-7 text-xs"
                        disabled={retry.isPending}
                        onClick={() => retry.mutate({ conversationId: detail.id, messageId: m.id })}
                      >
                        <RotateCcw className="h-3 w-3" />
                        {t("msg.retry")}
                      </Button>
                    )}
                  </div>
                </div>
              </Fragment>
            );
          })}
          {timeline.after.map((e) => (
            <EventMarker key={e.id} event={e} />
          ))}
          <div ref={bottomRef} />
        </div>
      </ScrollArea>

      {awaitingAccept ? (
        <AcceptBar onAccept={() => accept.mutate(detail.id)} pending={accept.isPending} />
      ) : (
        <form onSubmit={handleSubmit} className="flex items-center gap-2 border-t p-3">
          {canSuggest && (
            <Button
              type="button"
              variant="outline"
              size="icon"
              className="shrink-0"
              aria-label={t("conv.suggest")}
              title={t("conv.suggest")}
              disabled={suggestReply.isPending || !detail}
              onClick={() => {
                suggestReply.mutate(detail.id, {
                  onSuccess: (res) => setBody(res.suggestion),
                });
              }}
            >
              {suggestReply.isPending ? (
                <Loader2 className="h-4 w-4 animate-spin" />
              ) : (
                <Sparkles className="h-4 w-4" />
              )}
            </Button>
          )}
          <Input
            value={body}
            onChange={(e) => setBody(e.target.value)}
            placeholder={t("conv.composer")}
            disabled={!canSend || sending}
          />
          <Button type="submit" size="icon" disabled={!canSend || sending || !body.trim()}>
            <Send className="h-4 w-4" />
          </Button>
        </form>
      )}

      <ResolveDialog
        open={resolveOpen}
        onOpenChange={setResolveOpen}
        isSubmitting={resolve.isPending}
        onSubmit={(request) =>
          resolve.mutate(
            { conversationId: detail.id, request },
            { onSuccess: () => setResolveOpen(false) },
          )
        }
      />
      <SnoozeDialog
        open={snoozeOpen}
        onOpenChange={setSnoozeOpen}
        isSubmitting={snooze.isPending}
        onSubmit={(until) =>
          snooze.mutate(
            { conversationId: detail.id, until },
            { onSuccess: () => setSnoozeOpen(false) },
          )
        }
      />
      <FollowUpDialog
        open={followUpDialogOpen}
        onOpenChange={setFollowUpDialogOpen}
        conversationId={detail.id}
        isSubmitting={createFollowUp.isPending}
        onSubmit={(request) => {
          createFollowUp.mutate(request, {
            onSuccess: () => setFollowUpDialogOpen(false),
          });
        }}
      />
    </div>
  );
}
