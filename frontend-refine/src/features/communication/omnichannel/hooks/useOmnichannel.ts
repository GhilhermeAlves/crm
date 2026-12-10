import { useEffect, useState } from "react";
import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { OmnichannelService } from "../services/omnichannel.service";
import type {
  ChannelRequest,
  FollowUpRequest,
  InboxFilter,
  IgnoredContactRequest,
} from "../types/omnichannel.types";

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

export function useConversations(filter: InboxFilter = {}) {
  return useQuery({
    queryKey: ["omnichannel", "conversations", filter],
    queryFn: () => OmnichannelService.listConversations(filter, 0, 50),
    refetchInterval: INBOX_POLL_INTERVAL_MS,
    placeholderData: keepPreviousData,
  });
}

/** Mensagens carregadas ao abrir a conversa. */
export const MESSAGES_PAGE_SIZE = 30;

/** {@code messageCount}: quantas mensagens recentes carregar (a pesquisa pode pedir mais). */
export function useConversation(conversationId: string | null, messageCount = MESSAGES_PAGE_SIZE) {
  return useQuery({
    queryKey: ["omnichannel", "conversation", conversationId, { messageCount }],
    queryFn: () => OmnichannelService.getConversation(conversationId as string, 0, messageCount),
    enabled: !!conversationId,
    refetchInterval: INBOX_POLL_INTERVAL_MS,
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
      toast.error(error.message || "Erro ao enviar mensagem");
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
}

export function useTakeoverConversation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (conversationId: string) => OmnichannelService.takeover(conversationId),
    onSuccess: (_, conversationId) => {
      invalidateConversationScope(queryClient, conversationId);
      toast.success("Você assumiu a conversa. A IA autônoma foi suspensa.");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao assumir a conversa");
    },
  });
}

export function useReleaseConversation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (conversationId: string) => OmnichannelService.release(conversationId),
    onSuccess: (_, conversationId) => {
      invalidateConversationScope(queryClient, conversationId);
      toast.success("Atendimento automático (IA) restabelecido.");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao restabelecer o atendimento automático");
    },
  });
}

export function useAcceptConversation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (conversationId: string) => OmnichannelService.accept(conversationId),
    onSuccess: (_, conversationId) => {
      invalidateConversationScope(queryClient, conversationId);
      toast.success("Conversa aceita. Ela está em Meus.");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao aceitar a conversa");
    },
  });
}

export function useResolveConversation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (conversationId: string) => OmnichannelService.resolve(conversationId),
    onSuccess: (_, conversationId) => {
      invalidateConversationScope(queryClient, conversationId);
      toast.success("Conversa resolvida.");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao resolver a conversa");
    },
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
      toast.success("Conversa movida de fila.");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao mover a conversa de fila");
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
    "Fila criada.",
    "Erro ao criar a fila",
  );
}

export function useRenameQueue() {
  return useQueueMutation(
    ({ id, name }: { id: string; name: string }) => OmnichannelService.renameQueue(id, name),
    "Fila renomeada.",
    "Erro ao renomear a fila",
  );
}

export function useDeleteQueue() {
  return useQueueMutation(
    (id: string) => OmnichannelService.deleteQueue(id),
    "Fila removida. As conversas dela voltaram para Geral.",
    "Erro ao remover a fila",
  );
}

export function useSnoozeConversation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ conversationId, until }: { conversationId: string; until: string }) =>
      OmnichannelService.snooze(conversationId, until),
    onSuccess: (_, { conversationId }) => {
      invalidateConversationScope(queryClient, conversationId);
      toast.success("Conversa adiada.");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao adiar a conversa");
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
      toast.success("Follow-up agendado");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao agendar follow-up");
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
      toast.success("Follow-up cancelado");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao cancelar follow-up");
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
