import { t } from "@/i18n";
import { useEffect, useState } from "react";
import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useRealtimeStore } from "@/stores/realtime.store";
import { OmnichannelService } from "../services/omnichannel.service";
import type {
  BulkRequest,
  ChannelRequest,
  ConversationAction,
  FollowUpRequest,
  InboxFilter,
  IgnoredContactRequest,
  MessageSearchParams,
  QuickReplyRequest,
  SlaPolicy,
  ScheduleMessageRequest,
  ResolveRequest,
} from "../types/omnichannel.types";
import { agentLabel } from "../types/omnichannel.types";

// Canais --------------------------------------------------------------------

export function useChannels() {
  return useQuery({
    queryKey: ["omnichannel", "channels"],
    queryFn: () => OmnichannelService.listChannels(),
  });
}

export function useCreateChannel() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (data: ChannelRequest) => OmnichannelService.createChannel(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "channels"] });
      toast.success("Canal criado");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao criar canal");
    },
  });
}

export function useUpdateChannel() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, data }: { id: string; data: ChannelRequest }) =>
      OmnichannelService.updateChannel(id, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "channels"] });
      toast.success("Canal atualizado");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao atualizar canal");
    },
  });
}

export function useSetChannelStatus() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, status }: { id: string; status: "ACTIVE" | "INACTIVE" | "ERROR" }) =>
      OmnichannelService.setChannelStatus(id, status),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "channels"] });
      toast.success("Status atualizado");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao atualizar status");
    },
  });
}

export function useDeleteChannel() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => OmnichannelService.deleteChannel(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "channels"] });
      toast.success("Canal excluído");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao excluir canal");
    },
  });
}

// Inbox ---------------------------------------------------------------------

// Mensagens chegam pelo webhook do WhatsApp sem ação do usuário: a Inbox
// re-busca periodicamente (só com a aba visível) para refletir a conversa.
const INBOX_POLL_INTERVAL_MS = 5_000;
/** Com mensagem saindo, busca mais rápido para mostrar o desfecho do envio. */
const SENDING_POLL_INTERVAL_MS = 1_500;
const EVENTS_POLL_INTERVAL_MS = 15_000;
/** Com tempo real, a consulta periódica fica só como garantia. */
const LIVE_POLL_INTERVAL_MS = 60_000;

/** Intervalo da consulta periódica, conforme haja ou não conexão em tempo real. */
function usePollInterval(offlineMs: number): number {
  return useRealtimeStore((s) => s.connected) ? LIVE_POLL_INTERVAL_MS : offlineMs;
}

export function useConversations(filter: InboxFilter = {}) {
  const interval = usePollInterval(INBOX_POLL_INTERVAL_MS);
  return useQuery({
    queryKey: ["omnichannel", "conversations", filter],
    queryFn: () => OmnichannelService.listConversations(filter, 0, 50),
    refetchInterval: interval,
    placeholderData: keepPreviousData,
  });
}

/** Mensagens carregadas ao abrir a conversa. */
export const MESSAGES_PAGE_SIZE = 30;

/** {@code messageCount}: quantas mensagens recentes carregar (a pesquisa pode pedir mais). */
export function useConversation(conversationId: string | null, messageCount = MESSAGES_PAGE_SIZE) {
  const interval = usePollInterval(INBOX_POLL_INTERVAL_MS);
  return useQuery({
    queryKey: ["omnichannel", "conversation", conversationId, { messageCount }],
    queryFn: () => OmnichannelService.getConversation(conversationId as string, 0, messageCount),
    enabled: !!conversationId,
    refetchInterval: (query) =>
      query.state.data?.messages.content.some((m) => m.status === "PENDING")
        ? SENDING_POLL_INTERVAL_MS
        : interval,
    // Ao carregar mais da mesma conversa, mantém o que já está na tela.
    placeholderData: (previous) => (previous?.id === conversationId ? previous : undefined),
  });
}

/** Pesquisa nas mensagens da conversa (a partir de 2 letras). */
export function useMessageSearch(conversationId: string, q: string) {
  const text = q.trim();
  return useQuery({
    queryKey: ["omnichannel", "message-search", conversationId, text],
    queryFn: () => OmnichannelService.searchMessages(conversationId, text),
    enabled: text.length >= 2,
  });
}

/** Busca nas mensagens de todas as conversas (a partir de 2 letras). */
export function useSearchAllMessages(params: MessageSearchParams) {
  const q = params.q.trim();
  return useQuery({
    queryKey: ["omnichannel", "all-messages-search", { ...params, q }],
    queryFn: () => OmnichannelService.searchAllMessages({ ...params, q }),
    enabled: q.length >= 2,
    placeholderData: keepPreviousData,
  });
}

/** Ação em várias conversas: avisa quantas mudaram e quantas falharam. */
export function useBulkAction() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (request: BulkRequest) => OmnichannelService.runBulk(request),
    onSuccess: (result) => {
      queryClient.invalidateQueries({ queryKey: ["omnichannel"] });
      if (result.failed.length === 0) {
        toast.success(t("toast.bulk.ok", { n: result.succeeded.length }));
        return;
      }
      const reasons = Array.from(new Set(result.failed.map((f) => f.message))).join(" ");
      toast.error(
        t("toast.bulk.partial", { n: result.succeeded.length, failed: result.failed.length }),
        { description: reasons },
      );
    },
    onError: (error: Error) => {
      toast.error(error.message || t("toast.action.error"));
    },
  });
}

export function useSendMessage() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ conversationId, body }: { conversationId: string; body: string }) =>
      OmnichannelService.sendMessage(conversationId, body),
    onSuccess: (message) => {
      queryClient.invalidateQueries({
        queryKey: ["omnichannel", "conversation", message.conversationId],
      });
      queryClient.invalidateQueries({
        queryKey: ["omnichannel", "conversations"],
      });
    },
    onError: (error: Error) => {
      toast.error(error.message || t("toast.send.error"));
    },
  });
}

export function useSendMedia(conversationId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ file, caption }: { file: File; caption: string }) =>
      OmnichannelService.sendMedia(conversationId, file, caption),
    onSuccess: () => invalidateConversationScope(queryClient, conversationId),
    onError: (error: Error) => {
      toast.error(error.message || t("toast.send.error"));
    },
  });
}

/** Conteúdo do arquivo de uma mensagem. Ele não muda: fica em cache enquanto a tela está aberta. */
export function useMessageMedia(conversationId: string, messageId: string, enabled: boolean) {
  return useQuery({
    queryKey: ["omnichannel", "media", messageId],
    queryFn: () => OmnichannelService.getMedia(conversationId, messageId),
    enabled,
    staleTime: Infinity,
    retry: 1,
  });
}

export function useRetryMessage() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ conversationId, messageId }: { conversationId: string; messageId: string }) =>
      OmnichannelService.retryMessage(conversationId, messageId),
    // Também no erro: a mensagem pode ter mudado de situação.
    onSettled: (_data, _error, { conversationId }) => {
      invalidateConversationScope(queryClient, conversationId);
    },
    onError: (error: Error) => {
      toast.error(error.message || t("toast.retry.error"));
    },
  });
}

export function useMarkRead() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (conversationId: string) => OmnichannelService.markRead(conversationId),
    onSuccess: (_, conversationId) => {
      queryClient.invalidateQueries({
        queryKey: ["omnichannel", "conversation", conversationId],
      });
      queryClient.invalidateQueries({
        queryKey: ["omnichannel", "conversations"],
      });
    },
  });
}

function invalidateConversationScope(
  queryClient: ReturnType<typeof useQueryClient>,
  conversationId: string,
) {
  queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversations"] });
  queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversation", conversationId] });
  queryClient.invalidateQueries({ queryKey: ["omnichannel", "monitor"] });
}

export function useTakeoverConversation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (conversationId: string) => OmnichannelService.takeover(conversationId),
    onSuccess: (conversation, conversationId) => {
      invalidateConversationScope(queryClient, conversationId);
      toast.success(t("toast.takeover.ok", { agent: agentLabel(conversation?.agentName) }));
    },
    onError: (error: Error) => {
      toast.error(error.message || t("toast.takeover.error"));
    },
  });
}

export function useReleaseConversation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (conversationId: string) => OmnichannelService.release(conversationId),
    onSuccess: (conversation, conversationId) => {
      invalidateConversationScope(queryClient, conversationId);
      toast.success(t("toast.release.ok", { agent: agentLabel(conversation?.agentName) }));
    },
    onError: (error: Error) => {
      toast.error(error.message || t("toast.release.error"));
    },
  });
}

export function useAcceptConversation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (conversationId: string) => OmnichannelService.accept(conversationId),
    onSuccess: (_, conversationId) => {
      invalidateConversationScope(queryClient, conversationId);
      toast.success(t("toast.accept.ok"));
    },
    onError: (error: Error) => {
      toast.error(error.message || t("toast.accept.error"));
    },
  });
}

export function useResolveConversation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({
      conversationId,
      request,
    }: {
      conversationId: string;
      request?: ResolveRequest;
    }) => OmnichannelService.resolve(conversationId, request),
    onSuccess: (_, { conversationId }) => {
      invalidateConversationScope(queryClient, conversationId);
      toast.success(t("toast.resolve.ok"));
    },
    onError: (error: Error) => {
      toast.error(error.message || t("toast.resolve.error"));
    },
  });
}

const ACTION_TOASTS: Record<ConversationAction["type"], string> = {
  assign: t("toast.assign.ok"),
  unassign: t("toast.unassign.ok"),
  pending: t("toast.pending.ok"),
  unread: t("toast.unread.ok"),
  "restart-ai": t("toast.restartAi.ok"),
};

export function usePinConversation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ conversationId, pinned }: { conversationId: string; pinned: boolean }) =>
      OmnichannelService.setPinned(conversationId, pinned),
    onSuccess: (_, { pinned }) => {
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversations"] });
      toast.success(pinned ? t("toast.pin.ok") : t("toast.unpin.ok"));
    },
    onError: (error: Error) => {
      toast.error(error.message || t("toast.action.error"));
    },
  });
}

export function useConversationAction() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({
      conversationId,
      action,
    }: {
      conversationId: string;
      action: ConversationAction;
    }) => OmnichannelService.runAction(conversationId, action),
    onSuccess: (_, { conversationId, action }) => {
      invalidateConversationScope(queryClient, conversationId);
      toast.success(ACTION_TOASTS[action.type]);
    },
    onError: (error: Error) => {
      toast.error(error.message || t("toast.action.error"));
    },
  });
}

/** Pessoas que podem receber a conversa (só busca quando o menu abre). */
export function useInboxAgents(enabled: boolean) {
  return useQuery({
    queryKey: ["omnichannel", "agents"],
    queryFn: () => OmnichannelService.listAgents(),
    enabled,
    staleTime: 60_000,
  });
}

/** Marcos da conversa; a chave fica sob a da conversa, então as ações já a atualizam. */
export function useConversationEvents(conversationId: string | null) {
  const interval = usePollInterval(EVENTS_POLL_INTERVAL_MS);
  return useQuery({
    queryKey: ["omnichannel", "conversation", conversationId, "events"],
    queryFn: () => OmnichannelService.listEvents(conversationId as string),
    enabled: !!conversationId,
    refetchInterval: interval,
  });
}

/** Protocolos da conversa, do mais novo para o mais antigo. */
export function useConversationTickets(conversationId: string | null) {
  return useQuery({
    queryKey: ["omnichannel", "conversation", conversationId, "tickets"],
    queryFn: () => OmnichannelService.listTickets(conversationId as string),
    enabled: !!conversationId,
  });
}

export function useMoveToQueue() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ conversationId, queueId }: { conversationId: string; queueId: string | null }) =>
      OmnichannelService.moveToQueue(conversationId, queueId),
    onSuccess: (_, { conversationId }) => {
      invalidateConversationScope(queryClient, conversationId);
      queryClient.invalidateQueries({ queryKey: QUEUES_KEY });
      toast.success(t("toast.move.ok"));
    },
    onError: (error: Error) => {
      toast.error(error.message || t("toast.move.error"));
    },
  });
}

// Anotações da equipe e atalhos de mensagem ------------------------------------

export function useConversationNotes(conversationId: string | null) {
  const interval = usePollInterval(EVENTS_POLL_INTERVAL_MS);
  return useQuery({
    queryKey: ["omnichannel", "conversation", conversationId, "notes"],
    queryFn: () => OmnichannelService.listNotes(conversationId as string),
    enabled: !!conversationId,
    refetchInterval: interval,
  });
}

type NoteChange = { type: "add"; body: string } | { type: "delete"; id: string };

export function useChangeNote(conversationId: string) {
  const queryClient = useQueryClient();
  return useMutation<unknown, Error, NoteChange>({
    mutationFn: (change) =>
      change.type === "add"
        ? OmnichannelService.addNote(conversationId, change.body)
        : OmnichannelService.deleteNote(conversationId, change.id),
    onSuccess: () => {
      queryClient.invalidateQueries({
        queryKey: ["omnichannel", "conversation", conversationId, "notes"],
      });
    },
    onError: (error) => {
      toast.error(error.message || t("toast.note.error"));
    },
  });
}

export function useScheduledMessages(conversationId: string) {
  const interval = usePollInterval(EVENTS_POLL_INTERVAL_MS);
  return useQuery({
    queryKey: ["omnichannel", "conversation", conversationId, "scheduled"],
    queryFn: () => OmnichannelService.listScheduled(conversationId),
    refetchInterval: interval,
  });
}

type ScheduledChange =
  { type: "create"; request: ScheduleMessageRequest } | { type: "cancel"; id: string };

export function useChangeScheduled(conversationId: string) {
  const queryClient = useQueryClient();
  return useMutation<unknown, Error, ScheduledChange>({
    mutationFn: (change) =>
      change.type === "create"
        ? OmnichannelService.scheduleMessage(conversationId, change.request)
        : OmnichannelService.cancelScheduled(conversationId, change.id),
    onSuccess: (_, change) => {
      // Inclui a linha do tempo, que registra a mudança.
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversation", conversationId] });
      toast.success(t(change.type === "create" ? "toast.schedule.ok" : "toast.schedule.canceled"));
    },
    onError: (error) => {
      toast.error(error.message || t("toast.schedule.error"));
    },
  });
}

const QUICK_REPLIES_KEY = ["omnichannel", "quick-replies"];

export function useQuickReplies() {
  return useQuery({
    queryKey: QUICK_REPLIES_KEY,
    queryFn: () => OmnichannelService.listQuickReplies(),
    staleTime: 60_000,
  });
}

type QuickReplyChange =
  { type: "save"; id?: string; request: QuickReplyRequest } | { type: "delete"; id: string };

export function useChangeQuickReply() {
  const queryClient = useQueryClient();
  return useMutation<unknown, Error, QuickReplyChange>({
    mutationFn: (change) =>
      change.type === "save"
        ? OmnichannelService.saveQuickReply(change.request, change.id)
        : OmnichannelService.deleteQuickReply(change.id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: QUICK_REPLIES_KEY });
      toast.success(t("toast.quick.ok"));
    },
    onError: (error) => {
      toast.error(error.message || t("toast.quick.error"));
    },
  });
}

// Motivos de finalização ------------------------------------------------------

const CLOSE_REASONS_KEY = ["omnichannel", "close-reasons"];

export function useCloseReasons(enabled = true) {
  return useQuery({
    queryKey: CLOSE_REASONS_KEY,
    queryFn: () => OmnichannelService.listCloseReasons(),
    enabled,
    staleTime: 60_000,
  });
}

type CloseReasonChange =
  | { type: "create"; name: string }
  | { type: "rename"; id: string; name: string }
  | { type: "delete"; id: string };

export function useChangeCloseReason() {
  const queryClient = useQueryClient();
  return useMutation<unknown, Error, CloseReasonChange>({
    mutationFn: (change) => {
      if (change.type === "create") return OmnichannelService.createCloseReason(change.name);
      if (change.type === "rename")
        return OmnichannelService.renameCloseReason(change.id, change.name);
      return OmnichannelService.deleteCloseReason(change.id);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: CLOSE_REASONS_KEY });
      toast.success(t("toast.reason.ok"));
    },
    onError: (error) => {
      toast.error(error.message || t("toast.reason.error"));
    },
  });
}

// Prazos ----------------------------------------------------------------------

const SLA_KEY = ["omnichannel", "sla-policies"];

export function useSlaPolicies() {
  return useQuery({ queryKey: SLA_KEY, queryFn: () => OmnichannelService.listSlaPolicies() });
}

type SlaPolicyChange = { type: "save"; policy: SlaPolicy } | { type: "delete"; queueId: string };

export function useChangeSlaPolicy() {
  const queryClient = useQueryClient();
  return useMutation<unknown, Error, SlaPolicyChange>({
    mutationFn: (change) =>
      change.type === "save"
        ? OmnichannelService.saveSlaPolicy(change.policy)
        : OmnichannelService.deleteSlaPolicy(change.queueId),
    onSuccess: () => {
      // Os prazos aparecem na lista e no cabeçalho das conversas.
      queryClient.invalidateQueries({ queryKey: ["omnichannel"] });
      toast.success(t("toast.sla.ok"));
    },
    onError: (error) => {
      toast.error(error.message || t("toast.sla.error"));
    },
  });
}

// Filas (setores) ------------------------------------------------------------

const QUEUES_KEY = ["omnichannel", "queues"];

export function useQueues() {
  return useQuery({
    queryKey: QUEUES_KEY,
    queryFn: () => OmnichannelService.listQueues(),
  });
}

function useQueueMutation<TVars>(
  mutationFn: (vars: TVars) => Promise<unknown>,
  successMessage: string,
  errorMessage: string,
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: QUEUES_KEY });
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversations"] });
      toast.success(successMessage);
    },
    onError: (error: Error) => {
      toast.error(error.message || errorMessage);
    },
  });
}

export function useCreateQueue() {
  return useQueueMutation(
    (name: string) => OmnichannelService.createQueue(name),
    t("toast.sector.created"),
    t("toast.sector.createError"),
  );
}

export function useRenameQueue() {
  return useQueueMutation(
    ({ id, name }: { id: string; name: string }) => OmnichannelService.renameQueue(id, name),
    t("toast.sector.renamed"),
    t("toast.sector.renameError"),
  );
}

export function useDeleteQueue() {
  return useQueueMutation(
    (id: string) => OmnichannelService.deleteQueue(id),
    t("toast.sector.removed"),
    t("toast.sector.removeError"),
  );
}

export function useSnoozeConversation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ conversationId, until }: { conversationId: string; until: string }) =>
      OmnichannelService.snooze(conversationId, until),
    onSuccess: (_, { conversationId }) => {
      invalidateConversationScope(queryClient, conversationId);
      toast.success(t("toast.snooze.ok"));
    },
    onError: (error: Error) => {
      toast.error(error.message || t("toast.snooze.error"));
    },
  });
}

export function useOmnichannelPermissions() {
  const { can } = useAuthorization();
  return {
    canRead: can("omnichannel:read"),
    canSend: can("omnichannel:send"),
    canCreate: can("omnichannel:create"),
    canUpdate: can("omnichannel:update"),
    canDelete: can("omnichannel:delete"),
    canTakeover: can("omnichannel:takeover"),
    /** Aba Todos e cadastro de filas: quem gerencia o Inbox (CRM_ADMIN passa sempre). */
    canSeeAll: can("omnichannel:update"),
    canMonitor: can("omnichannel:monitor"),
    canFollowUpRead: can("omnichannel:followup:read"),
    canFollowUpManage: can("omnichannel:followup"),
  };
}

// Follow-ups (Sprint 4) ------------------------------------------------------

export function useConversationFollowUps(conversationId: string | null) {
  return useQuery({
    queryKey: ["omnichannel", "conversation", conversationId, "follow-ups"],
    queryFn: () => OmnichannelService.listFollowUps(conversationId as string, 0, 30),
    enabled: !!conversationId,
  });
}

export function useCreateFollowUp(conversationId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (data: FollowUpRequest) => OmnichannelService.createFollowUp(data),
    onSuccess: () => {
      queryClient.invalidateQueries({
        queryKey: ["omnichannel", "conversation", conversationId, "follow-ups"],
      });
      toast.success(t("toast.followup.created"));
    },
    onError: (error: Error) => {
      toast.error(error.message || t("toast.followup.createError"));
    },
  });
}

export function useCancelFollowUp(conversationId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (followUpId: string) => OmnichannelService.cancelFollowUp(followUpId),
    onSuccess: () => {
      queryClient.invalidateQueries({
        queryKey: ["omnichannel", "conversation", conversationId, "follow-ups"],
      });
      toast.success(t("toast.followup.cancelled"));
    },
    onError: (error: Error) => {
      toast.error(error.message || t("toast.followup.cancelError"));
    },
  });
}

// Contatos ignorados ----------------------------------------------------------

export function useIgnoredContacts() {
  return useQuery({
    queryKey: ["omnichannel", "ignored-contacts"],
    queryFn: () => OmnichannelService.listIgnoredContacts(),
  });
}

export function useAddIgnoredContact() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (data: IgnoredContactRequest) => OmnichannelService.addIgnoredContact(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "ignored-contacts"] });
      // O servidor tira os ignorados da lista e das contagens.
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversations"] });
      toast.success("Contato adicionado à lista de ignorados");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao adicionar contato");
    },
  });
}

export function useUpdateIgnoredContact() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, data }: { id: string; data: IgnoredContactRequest }) =>
      OmnichannelService.updateIgnoredContact(id, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "ignored-contacts"] });
      // O servidor tira os ignorados da lista e das contagens.
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversations"] });
      toast.success("Contato atualizado");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao atualizar contato");
    },
  });
}

export function useRemoveIgnoredContact() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => OmnichannelService.removeIgnoredContact(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "ignored-contacts"] });
      // O servidor tira os ignorados da lista e das contagens.
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversations"] });
      toast.success("Contato removido da lista");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao remover contato");
    },
  });
}

// Relógio do Inbox ----------------------------------------------------------

/** Hora atual que se atualiza sozinha (cronômetro de espera e horário relativo). */
export function useNow(intervalMs = 30_000): Date {
  const [now, setNow] = useState(() => new Date());
  useEffect(() => {
    const id = setInterval(() => setNow(new Date()), intervalMs);
    return () => clearInterval(id);
  }, [intervalMs]);
  return now;
}
