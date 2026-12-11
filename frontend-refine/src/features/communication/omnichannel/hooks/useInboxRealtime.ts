import { useEffect } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { listenRealtime } from "@/lib/realtimeClient";
import { useRealtimeStore } from "@/stores/realtime.store";
import { OmnichannelService } from "../services/omnichannel.service";
import type { InboxRealtimeEvent } from "../types/omnichannel.types";

/** Várias mudanças seguidas viram uma atualização por intervalo. */
export const REFRESH_INTERVAL_MS = 1_000;

/**
 * Escuta os avisos da caixa de entrada e atualiza o que está na tela. O aviso só diz o
 * que mudou; os dados vêm da API, com as permissões de sempre. Sem conexão, as consultas
 * periódicas de useOmnichannel voltam ao ritmo normal.
 */
export function useInboxRealtime(companyId: string | null | undefined) {
  const queryClient = useQueryClient();

  useEffect(() => {
    if (!companyId) return;
    const { setConnected } = useRealtimeStore.getState();
    let timer: ReturnType<typeof setTimeout> | null = null;
    let pending = false;
    let everyConversation = false;
    const conversationIds = new Set<string>();

    const flush = () => {
      pending = false;
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversations"] });
      if (everyConversation) {
        queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversation"] });
      } else {
        conversationIds.forEach((id) =>
          queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversation", id] }),
        );
      }
      everyConversation = false;
      conversationIds.clear();
      timer = setTimeout(() => {
        timer = null;
        if (pending) flush();
      }, REFRESH_INTERVAL_MS);
    };

    const changed = (conversationId?: string) => {
      if (conversationId) conversationIds.add(conversationId);
      else everyConversation = true;
      pending = true;
      if (!timer) flush();
    };

    const stop = listenRealtime({
      connect: async () => {
        const { ticket, inboxTopic } = await OmnichannelService.realtimeTicket();
        return { ticket, topic: inboxTopic };
      },
      onMessage: (body) => changed((JSON.parse(body) as InboxRealtimeEvent).conversationId),
      onOpen: () => {
        setConnected(true);
        // O que mudou enquanto estava sem conexão.
        changed();
      },
      onClose: () => setConnected(false),
    });

    return () => {
      if (timer) clearTimeout(timer);
      setConnected(false);
      stop();
    };
  }, [companyId, queryClient]);
}
