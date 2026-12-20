"use client";

import { t } from "@/i18n";
import { Fragment, useEffect, useRef, useState } from "react";
import {
  AlarmClock,
  Bot,
  CalendarClock,
  Clock,
  Loader2,
  MailOpen,
  RefreshCw,
  RotateCcw,
  Undo2,
  UserX,
  Workflow,
  Globe,
} from "lucide-react";
import { LionIcon } from "@/components/brand/LionIcon";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { ScrollArea } from "@/components/ui/scroll-area";
import { Badge } from "@/components/ui/badge";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { EmptyState } from "@/components/common/EmptyState";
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
  useConversationNotes,
  useChangeNote,
  useRetryMessage,
  useSendMedia,
  useChangeScheduled,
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
  type ConversationEvent,
  type ConversationNote,
  agentLabel,
} from "../types/omnichannel.types";
import { FollowUpDialog } from "./FollowUpDialog";
import { ThreadHeader } from "./thread/ThreadHeader";
import { HighlightedText } from "./thread/HighlightedText";
import { ThreadSearch } from "./thread/ThreadSearch";
import { ResolveDialog } from "./thread/ResolveDialog";
import { SnoozeDialog } from "./thread/SnoozeDialog";
import { AcceptBar } from "./thread/AcceptBar";
import { Composer } from "./thread/Composer";
import { EventMarker } from "./thread/EventMarker";
import { MessageAttachment } from "./thread/MessageAttachment";
import { NoteMarker } from "./thread/NoteMarker";
import { StatusMenu, type StatusMenuItem } from "./thread/StatusMenu";
import { TransferMenu } from "./thread/TransferMenu";
import { OriginMarker, OriginTag } from "./thread/OriginMarker";
import { windowStatus } from "../utils/window";
import { ScheduleDialog } from "./thread/ScheduleDialog";
import { ScheduledList } from "./thread/ScheduledList";
import { TemplateDialog } from "./thread/TemplateDialog";
import { WindowNotice } from "./thread/WindowNotice";
import { ChannelNotice } from "./thread/ChannelNotice";
import { FlowRunBar } from "./thread/FlowRunBar";
import { RunFlowDialog } from "./thread/RunFlowDialog";
import { QuerySystemDialog } from "./thread/QuerySystemDialog";
import { conversationTitle, firstResponseMinutes, isAutomaticOrigin } from "../utils/inbox";
import { isMediaLabel } from "../utils/media";
import { formatSnooze, isSnoozed } from "../utils/snooze";
import { byTime, placeEvents } from "../utils/timeline";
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
  /** Canal apagado ou desligado: a conversa não envia, e o aviso leva aos canais. */
  channelProblem?: "removed" | "inactive" | null;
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
  channelProblem,
}: Props) {
  const [noteToDelete, setNoteToDelete] = useState<ConversationNote | null>(null);
  const [scheduling, setScheduling] = useState<{ body: string; onSaved: () => void } | null>(null);
  const [templateOpen, setTemplateOpen] = useState(false);
  const [followUpDialogOpen, setFollowUpDialogOpen] = useState(false);
  const [snoozeOpen, setSnoozeOpen] = useState(false);
  const [restartOpen, setRestartOpen] = useState(false);
  const [flowOpen, setFlowOpen] = useState(false);
  const [queryOpen, setQueryOpen] = useState(false);
  const [resolveOpen, setResolveOpen] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);
  const [searchTerm, setSearchTerm] = useState("");
  const [focusId, setFocusId] = useState<string | null>(null);
  const bottomRef = useRef<HTMLDivElement>(null);
  const { canTakeover, canUpdate, canFollowUpRead, canFollowUpManage } =
    useOmnichannelPermissions();
  const accept = useAcceptConversation();
  const action = useConversationAction();
  const { data: events = [] } = useConversationEvents(detail ? detail.id : null);
  const { data: notes = [] } = useConversationNotes(detail ? detail.id : null);
  const changeNote = useChangeNote(detail?.id ?? "");
  const changeScheduled = useChangeScheduled(detail?.id ?? "");
  const retry = useRetryMessage();
  const sendMedia = useSendMedia(detail?.id ?? "");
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
  const lastNoteId = notes.at(-1)?.id;
  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [lastMessageId, lastNoteId]);

  const closeSearch = () => {
    setSearchOpen(false);
    setSearchTerm("");
    setFocusId(null);
  };
  const conversationId = detail?.id;
  useEffect(() => {
    closeSearch();
    setTemplateOpen(false);
  }, [conversationId]);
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
      <div className="flex h-full items-center justify-center gap-2 text-muted-foreground">
        <Loader2 className="h-4 w-4 animate-spin" /> {t("conv.loading")}
      </div>
    );
  }

  if (!detail) {
    return (
      <div className="flex h-full items-center justify-center p-4">
        <EmptyState title={t("conv.select.title")} description={t("conv.select.text")} />
      </div>
    );
  }

  const humanMode = detail.mode === "HUMAN";
  const handoffPending = takeover.isPending || release.isPending;
  const nextFollowUp =
    !detail.isGroup && (canFollowUpRead || canFollowUpManage)
      ? followUps.data?.content.find((f) => f.status === "PENDING")
      : undefined;
  const resolved = detail.status === "CLOSED";
  const windowClosed = windowStatus(detail.window)?.state === "closed";
  // Sem dono, quem pode responder precisa aceitar antes (layout ClickMassa).
  const awaitingAccept = !detail.assigneeId && (canSend || canTakeover);

  const canAssign = canTakeover || canUpdate;
  const run = (next: ConversationAction, onSuccess?: () => void) =>
    action.mutate({ conversationId: detail.id, action: next }, { onSuccess });
  const waiting = !detail.assigneeId && humanMode && !resolved && !isSnoozed(detail.snoozedUntil);
  const timeline = placeEvents(
    detail.messages.content,
    byTime<ConversationEvent | ConversationNote>([...events, ...notes]),
    detail.messages.totalElements > detail.messages.content.length,
  );

  const marker = (item: ConversationEvent | ConversationNote) =>
    "type" in item ? (
      <EventMarker key={item.id} event={item} />
    ) : (
      <NoteMarker key={item.id} note={item} onDelete={setNoteToDelete} />
    );

  const options: (StatusMenuItem | false)[] = [
    (canSend || canUpdate) && {
      label: t("conv.status.unread"),
      icon: MailOpen,
      // Sai da conversa: aberta, ela voltaria a contar como lida.
      onSelect: () => run({ type: "unread" }, onBack),
    },
    canAssign &&
      !waiting && {
        label: t("conv.status.pending"),
        icon: Undo2,
        onSelect: () => run({ type: "pending" }),
      },
    canUpdate &&
      !resolved && {
        label: t("conv.status.snooze"),
        icon: AlarmClock,
        onSelect: () => setSnoozeOpen(true),
      },
    canFollowUpManage &&
      !detail.isGroup && {
        label: t("followup.schedule"),
        icon: CalendarClock,
        disabled: humanMode || createFollowUp.isPending,
        hint: humanMode ? t("followup.suspended") : undefined,
        onSelect: () => setFollowUpDialogOpen(true),
      },
    canTakeover &&
      !detail.isGroup &&
      humanMode && {
        label: t("conv.status.returnBot", { agent: agentLabel(detail.agentName) }),
        icon: LionIcon,
        disabled: handoffPending,
        onSelect: () => release.mutate(detail.id),
      },
    canTakeover &&
      !detail.isGroup && {
        label: t("conv.restartAi"),
        icon: RefreshCw,
        hint: t("conv.restartAiHint", { agent: agentLabel(detail.agentName) }),
        onSelect: () => setRestartOpen(true),
      },
    canSend &&
      !detail.isGroup && {
        label: "Executar fluxo",
        icon: Workflow,
        onSelect: () => setFlowOpen(true),
      },
    canSend &&
      !detail.isGroup && {
        label: "Consultar sistema",
        icon: Globe,
        onSelect: () => setQueryOpen(true),
      },
    !!onIgnore && { label: t("conv.ignore"), icon: UserX, onSelect: onIgnore },
  ];

  return (
    <div className="flex h-full min-h-0 flex-col">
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
        agentName={detail.agentName}
        firstResponseMinutes={firstResponseMinutes(detail.createdAt, detail.firstResponseAt)}
        sla={detail.sla}
        showOwner
        hasAssignee={!!detail.assigneeId}
        assigneeName={detail.assigneeName}
        onResolve={canUpdate && !resolved ? () => setResolveOpen(true) : undefined}
        resolvePending={resolve.isPending}
        snoozedLabel={isSnoozed(detail.snoozedUntil) ? formatSnooze(detail.snoozedUntil!) : null}
        modePending={handoffPending}
        onTakeover={canTakeover && !detail.isGroup ? () => takeover.mutate(detail.id) : undefined}
        onToggleSearch={() => (searchOpen ? closeSearch() : setSearchOpen(true))}
        searchOpen={searchOpen}
        onToggleContact={onToggleContact}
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
            <StatusMenu items={options.filter((o): o is StatusMenuItem => !!o)} />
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

      {nextFollowUp && (
        <div className="flex flex-wrap items-center gap-2 border-b px-4 py-2 text-sm">
          <CalendarClock className="h-4 w-4 text-muted-foreground" />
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
              className="ml-auto h-7"
              disabled={cancelFollowUp.isPending}
              onClick={() => cancelFollowUp.mutate(nextFollowUp.id)}
            >
              {t("common.cancel")}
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
                {timeline.before.get(m.id)?.map(marker)}
                {automatic && startsBlock && <OriginMarker origin={automatic} at={m.createdAt} />}
                <div
                  id={`message-${m.id}`}
                  className={cn("flex", outbound ? "justify-end" : "justify-start")}
                >
                  <div
                    className={cn(
                      "max-w-[88%] rounded-2xl px-4 py-2 text-sm shadow-sm sm:max-w-[75%]",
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
                    {m.media && (
                      <MessageAttachment
                        conversationId={detail.id}
                        messageId={m.id}
                        media={m.media}
                      />
                    )}
                    {!isMediaLabel(m) && (
                      <p className="whitespace-pre-wrap break-words">
                        <HighlightedText text={m.body} term={searchTerm} />
                      </p>
                    )}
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
                    {outbound && m.status === "FAILED" && canSend && !windowClosed && (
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
          {timeline.after.map(marker)}
          <div ref={bottomRef} />
        </div>
      </ScrollArea>

      <ScheduledList conversationId={detail.id} canSend={canSend} />
      <FlowRunBar conversationId={detail.id} canStop={canSend} />
      {detail.window && (
        <WindowNotice
          window={detail.window}
          onUseTemplate={canSend && !awaitingAccept ? () => setTemplateOpen(true) : undefined}
        />
      )}
      {channelProblem && <ChannelNotice problem={channelProblem} />}
      {awaitingAccept ? (
        <AcceptBar onAccept={() => accept.mutate(detail.id)} pending={accept.isPending} />
      ) : (
        <Composer
          key={`composer-${detail.id}`}
          conversationId={detail.id}
          customer={{
            name: detail.isGroup ? "" : (detail.contactName ?? ""),
            phone: detail.externalPhone,
          }}
          canSend={canSend && !windowClosed}
          canNote={canSend || canUpdate}
          sending={sending || sendMedia.isPending}
          onSend={onSend}
          onSendFile={(file, caption, onSent) =>
            sendMedia.mutate({ file, caption }, { onSuccess: onSent })
          }
          onSchedule={canSend ? (body, onSaved) => setScheduling({ body, onSaved }) : undefined}
        />
      )}

      {templateOpen && (
        <TemplateDialog
          conversationId={detail.id}
          channelId={detail.channelId}
          customerName={detail.contactName?.split(" ")[0] ?? ""}
          onClose={() => setTemplateOpen(false)}
        />
      )}
      {scheduling && (
        <ScheduleDialog
          initialBody={scheduling.body}
          hasWindow={!!detail.window}
          isSubmitting={changeScheduled.isPending}
          onClose={() => setScheduling(null)}
          onSubmit={(request) =>
            changeScheduled.mutate(
              { type: "create", request },
              {
                onSuccess: () => {
                  scheduling.onSaved();
                  setScheduling(null);
                },
              },
            )
          }
        />
      )}
      <RunFlowDialog conversationId={detail.id} open={flowOpen} onOpenChange={setFlowOpen} />
      {queryOpen && (
        <QuerySystemDialog
          conversationId={detail.id}
          open={queryOpen}
          onOpenChange={setQueryOpen}
        />
      )}
      <ConfirmDialog
        open={restartOpen}
        onOpenChange={setRestartOpen}
        title={t("conv.restartAiTitle", { agent: agentLabel(detail.agentName) })}
        description={t("conv.restartAiText", { agent: agentLabel(detail.agentName) })}
        confirmLabel={t("conv.restartAi")}
        isLoading={action.isPending}
        onConfirm={() => run({ type: "restart-ai" }, () => setRestartOpen(false))}
      />
      <ConfirmDialog
        open={noteToDelete !== null}
        onOpenChange={(open) => !open && setNoteToDelete(null)}
        title={t("note.deleteTitle")}
        description={t("note.deleteText")}
        confirmLabel={t("common.remove")}
        variant="destructive"
        isLoading={changeNote.isPending}
        onConfirm={() =>
          noteToDelete &&
          changeNote.mutate(
            { type: "delete", id: noteToDelete.id },
            { onSuccess: () => setNoteToDelete(null) },
          )
        }
      />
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
