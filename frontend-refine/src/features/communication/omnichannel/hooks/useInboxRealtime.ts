import { useEffect } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { Client, ReconnectionTimeMode } from "@stomp/stompjs";
import { useRealtimeStore } from "@/stores/realtime.store";
import { OmnichannelService } from "../services/omnichannel.service";
import type { InboxRealtimeEvent } from "../types/omnichannel.types";

/** Várias mudanças seguidas viram uma atualização por intervalo. */
export const REFRESH_INTERVAL_MS = 1_000;
const FIRST_RETRY_MS = 2_000;
const MAX_RETRY_MS = 60_000;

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
    let topic = "";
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

    const client = new Client({
      brokerURL: `${window.location.protocol === "https:" ? "wss" : "ws"}://${window.location.host}/api/v1/ws`,
      reconnectDelay: FIRST_RETRY_MS,
      maxReconnectDelay: MAX_RETRY_MS,
      reconnectTimeMode: ReconnectionTimeMode.EXPONENTIAL,
      heartbeatIncoming: 20_000,
      heartbeatOutgoing: 20_000,
      beforeConnect: async () => {
        try {
          const issued = await OmnichannelService.realtimeTicket();
          topic = issued.inboxTopic;
          client.connectHeaders = { ticket: issued.ticket };
        } catch {
          // Sem bilhete o servidor recusa, e a próxima tentativa pede outro.
          client.connectHeaders = {};
        }
      },
      onConnect: () => {
        client.subscribe(topic, (message) => {
          changed((JSON.parse(message.body) as InboxRealtimeEvent).conversationId);
        });
        setConnected(true);
        // O que mudou enquanto estava sem conexão.
        changed();
      },
      onWebSocketClose: () => setConnected(false),
    });
    client.activate();

    return () => {
      if (timer) clearTimeout(timer);
      setConnected(false);
      void client.deactivate();
    };
  }, [companyId, queryClient]);
}
