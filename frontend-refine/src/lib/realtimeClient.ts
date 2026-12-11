import { Client, ReconnectionTimeMode } from "@stomp/stompjs";

const FIRST_RETRY_MS = 2_000;
const MAX_RETRY_MS = 60_000;

type Options = {
  /** Pede um bilhete novo e diz qual tópico escutar. Chamado a cada tentativa de conexão. */
  connect: () => Promise<{ ticket: string; topic: string }>;
  onMessage: (body: string) => void;
  onOpen: () => void;
  onClose: () => void;
};

/** Escuta um tópico do servidor, reconectando sozinho. Devolve a função que encerra. */
export function listenRealtime({ connect, onMessage, onOpen, onClose }: Options): () => void {
  let topic = "";
  const client = new Client({
    brokerURL: `${window.location.protocol === "https:" ? "wss" : "ws"}://${window.location.host}/api/v1/ws`,
    reconnectDelay: FIRST_RETRY_MS,
    maxReconnectDelay: MAX_RETRY_MS,
    reconnectTimeMode: ReconnectionTimeMode.EXPONENTIAL,
    heartbeatIncoming: 20_000,
    heartbeatOutgoing: 20_000,
    beforeConnect: async () => {
      try {
        const issued = await connect();
        topic = issued.topic;
        client.connectHeaders = { ticket: issued.ticket };
      } catch {
        // Sem bilhete o servidor recusa, e a próxima tentativa pede outro.
        client.connectHeaders = {};
      }
    },
    onConnect: () => {
      client.subscribe(topic, (message) => onMessage(message.body));
      onOpen();
    },
    onWebSocketClose: onClose,
  });
  client.activate();
  return () => void client.deactivate();
}
