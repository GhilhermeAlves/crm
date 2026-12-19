import { useEffect, useState } from "react";
import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { t } from "@/i18n";
import { listenRealtime } from "@/lib/realtimeClient";
import { OmnichannelService } from "@/features/communication/omnichannel/services/omnichannel.service";
import { TeamChatService } from "../services/teamChat.service";
import type { CreateTeamChatRequest } from "../types/teamChat.types";

const LIST_KEY = ["team-chats", "list"];
const messagesKey = (chatId: string) => ["team-chats", "messages", chatId];

/** Tamanho da página do servidor: página cheia = pode haver mensagens mais antigas. */
const PAGE_SIZE = 50;
const LIST_POLL_MS = 15_000;
const MESSAGES_POLL_MS = 5_000;
/** Com tempo real, a consulta periódica é só uma garantia. */
const CONNECTED_POLL_MS = 60_000;

const showError = (error: Error) => {
  toast.error(error.message || t("team.error"));
};

export function useTeamChats(enabled: boolean, connected: boolean) {
  return useQuery({
    queryKey: LIST_KEY,
    queryFn: () => TeamChatService.list(),
    enabled,
    refetchInterval: connected ? CONNECTED_POLL_MS : LIST_POLL_MS,
  });
}

export function useTeamPeople() {
  return useQuery({ queryKey: ["team-chats", "people"], queryFn: () => TeamChatService.people() });
}

/** Mensagens em ordem de envio; `fetchNextPage` traz as mais antigas. */
export function useTeamMessages(chatId: string, connected: boolean) {
  return useInfiniteQuery({
    queryKey: messagesKey(chatId),
    queryFn: ({ pageParam }) => TeamChatService.messages(chatId, pageParam),
    initialPageParam: undefined as number | undefined,
    getNextPageParam: (page) => (page.length < PAGE_SIZE ? undefined : page[0].seq),
    select: (data) => [...data.pages].reverse().flat(),
    refetchInterval: connected ? CONNECTED_POLL_MS : MESSAGES_POLL_MS,
  });
}

/** Escuta os avisos da própria pessoa. Devolve se há conexão. */
export function useTeamChatRealtime(enabled: boolean, companyId: string | null | undefined) {
  const queryClient = useQueryClient();
  const [connected, setConnected] = useState(false);
  useEffect(() => {
    if (!enabled || !companyId) return;
    const stop = listenRealtime({
      connect: async () => {
        const { ticket, teamChatTopic } = await OmnichannelService.realtimeTicket();
        return { ticket, topic: teamChatTopic };
      },
      onMessage: (body) => {
        const { chatId } = JSON.parse(body) as { chatId: string };
        queryClient.invalidateQueries({ queryKey: LIST_KEY });
        queryClient.invalidateQueries({ queryKey: messagesKey(chatId) });
      },
      onOpen: () => {
        setConnected(true);
        // O que chegou enquanto estava sem conexão.
        queryClient.invalidateQueries({ queryKey: ["team-chats"] });
      },
      onClose: () => setConnected(false),
    });
    return () => {
      setConnected(false);
      stop();
    };
  }, [enabled, companyId, queryClient]);
  return connected;
}

export function useCreateTeamChat() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (request: CreateTeamChatRequest) => TeamChatService.create(request),
    // Espera a lista nova: a conversa criada abre em seguida.
    onSuccess: () => queryClient.invalidateQueries({ queryKey: LIST_KEY }),
    onError: showError,
  });
}

export function useSendTeamMessage(chatId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: string) => TeamChatService.send(chatId, body),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: messagesKey(chatId) });
      queryClient.invalidateQueries({ queryKey: LIST_KEY });
    },
    onError: showError,
  });
}

export function useMarkTeamChatRead(chatId: string) {
  const queryClient = useQueryClient();
  // Sem aviso de erro: a próxima mensagem ou abertura tenta de novo.
  return useMutation({
    mutationFn: (upTo: number) => TeamChatService.markRead(chatId, upTo),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: LIST_KEY }),
  });
}

type GroupChange =
  | { type: "rename"; name: string }
  | { type: "add"; userIds: string[] }
  | { type: "remove"; userId: string };

export function useChangeGroup(chatId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (change: GroupChange) => {
      if (change.type === "rename") return TeamChatService.rename(chatId, change.name);
      if (change.type === "add") return TeamChatService.addMembers(chatId, change.userIds);
      return TeamChatService.removeMember(chatId, change.userId);
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: LIST_KEY }),
    onError: showError,
  });
}

/** Apaga a conversa para todos os participantes. */
export function useDeleteTeamChat(chatId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => TeamChatService.remove(chatId),
    onSuccess: () => {
      toast.success(t("team.deleted"));
      queryClient.removeQueries({ queryKey: messagesKey(chatId) });
      return queryClient.invalidateQueries({ queryKey: LIST_KEY });
    },
    onError: showError,
  });
}
