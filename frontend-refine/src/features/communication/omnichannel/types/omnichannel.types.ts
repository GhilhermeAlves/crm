import type { PageResponse } from "@/types/page";
// ---------------------------------------------------------------------------
// Domínio omnichannel (Sprint 16) — tipos espelhando as respostas da API.
// ---------------------------------------------------------------------------

export type ChannelType = "WHATSAPP" | "INSTAGRAM";

export type ChannelProvider = "EVOLUTION" | "META_CLOUD" | "META_INSTAGRAM" | "FAKE";

export type ChannelStatus = "ACTIVE" | "INACTIVE" | "ERROR";

export type ConversationStatus = "OPEN" | "CLOSED";

/** Modo de atendimento (Sprint 3 - Human Takeover): AUTOMATIC = IA autônoma
 * habilitada; HUMAN = um humano assumiu e a IA está suspensa. */
export type ConversationMode = "AUTOMATIC" | "HUMAN";

export type MessageDirection = "INBOUND" | "OUTBOUND";

export type MessageStatus = "PENDING" | "SENT" | "DELIVERED" | "READ" | "FAILED";

export type MessageType = "TEXT";

export type Channel = {
  id: string;
  companyId: string;
  type: ChannelType;
  provider: ChannelProvider;
  name: string;
  status: ChannelStatus;
  externalId: string | null;
  config: string | null;
  secretsRef: string | null;
  /** Descarta mensagens de grupo (padrão). */
  ignoreGroups?: boolean;
  createdAt: string;
  updatedAt: string;
};

export type Conversation = {
  id: string;
  channelId: string;
  contactId: string | null;
  externalPhone: string;
  status: ConversationStatus;
  mode: ConversationMode;
  lastMessageAt: string | null;
  lastMessage: string | null;
  unreadCount: number;
  createdAt: string;
} & ConversationInboxFields;

/** Campos do Inbox (layout ClickMassa) comuns à lista e ao detalhe. */
export type ConversationInboxFields = {
  /** Nome do contato vinculado; sem ele a UI usa o telefone. */
  contactName: string | null;
  contactAvatarUrl: string | null;
  channelName: string | null;
  /** Setor/fila; sem ela a UI mostra "Geral". */
  queueId: string | null;
  queueName: string | null;
  /** Dono da conversa; null = "Sem dono". */
  assigneeId: string | null;
  assigneeName: string | null;
  /** Desde quando o contato espera resposta; null = respondido. */
  waitingSince: string | null;
  firstResponseAt: string | null;
  snoozedUntil: string | null;
  isGroup: boolean;
};

export type Message = {
  id: string;
  conversationId: string;
  direction: MessageDirection;
  senderPhone: string | null;
  recipientPhone: string | null;
  type: MessageType;
  body: string;
  status: MessageStatus;
  externalMessageId: string | null;
  providerError: string | null;
  sentAt: string | null;
  createdAt: string;
  origin: MessageOrigin;
  /** Nome do atendente ou do fluxo que enviou. */
  senderName: string | null;
};

/** Resultado da pesquisa dentro da conversa. */
export type MessageSearchResult = {
  id: string;
  createdAt: string;
  /** Quantas mensagens são mais novas que ela. */
  position: number;
};

export type ConversationDetail = {
  id: string;
  channelId: string;
  contactId: string | null;
  externalPhone: string;
  status: ConversationStatus;
  mode: ConversationMode;
  lastMessageAt: string | null;
  unreadCount: number;
  messages: Page<Message>;
  createdAt: string;
} & ConversationInboxFields;

export type Page<T> = PageResponse<T>;

export type ChannelRequest = {
  name: string;
  type: ChannelType;
  provider: ChannelProvider;
  externalId?: string;
  config?: string;
  secretsRef?: string;
  status?: ChannelStatus;
  ignoreGroups?: boolean;
};

/** Abas do Inbox (layout ClickMassa). */
export type ConversationQueueState = "MINE" | "PENDING" | "AI" | "SNOOZED" | "RESOLVED" | "ALL";

/** Fila (setor) de atendimento. */
export type InboxQueue = {
  id: string;
  name: string;
  /** Conversas abertas nesta fila. */
  openConversations: number;
};

/** Quem gerou a mensagem. */
export type MessageOrigin = "CONTACT" | "AGENT" | "AI" | "FLOW" | "SYSTEM";

export type InboxTabCounts = Record<ConversationQueueState, number>;

export type InboxSort = "RECENT" | "OLDEST";

/** Filtros da lista do Inbox (aplicados no servidor). */
export type InboxFilter = {
  tab?: ConversationQueueState;
  q?: string;
  channelId?: string;
  channelType?: ChannelType;
  queueId?: string;
  sort?: InboxSort;
};

/** Página do Inbox com a contagem de cada aba (mesmos filtros, sem a aba). */
export type InboxListResponse = Page<Conversation> & {
  counts: Partial<InboxTabCounts>;
};

// ---------------------------------------------------------------------------
// Rótulos (UI em pt-BR)
// ---------------------------------------------------------------------------

export const CHANNEL_STATUS_LABELS: Record<ChannelStatus, string> = {
  ACTIVE: "Ativo",
  INACTIVE: "Inativo",
  ERROR: "Erro",
};

export const CHANNEL_PROVIDER_LABELS: Record<ChannelProvider, string> = {
  EVOLUTION: "Evolution API",
  META_CLOUD: "WhatsApp Oficial (Meta Cloud API)",
  META_INSTAGRAM: "Instagram Direct (Meta)",
  FAKE: "Fake (desenvolvimento)",
};

export const CONVERSATION_STATUS_LABELS: Record<ConversationStatus, string> = {
  OPEN: "Aberta",
  CLOSED: "Fechada",
};

export const CONVERSATION_MODE_LABELS: Record<ConversationMode, string> = {
  AUTOMATIC: "IA autônoma",
  HUMAN: "Atendimento humano",
};

export const INBOX_TAB_LABELS: Record<ConversationQueueState, string> = {
  MINE: "Meus",
  PENDING: "Pendentes",
  AI: "Com a IA",
  SNOOZED: "Adiadas",
  RESOLVED: "Resolvidos",
  ALL: "Todos",
};

export const MESSAGE_ORIGIN_LABELS: Record<MessageOrigin, string> = {
  CONTACT: "Contato",
  AGENT: "Atendente",
  AI: "IA",
  FLOW: "Fluxo",
  SYSTEM: "Sistema",
};

export const MESSAGE_STATUS_LABELS: Record<MessageStatus, string> = {
  PENDING: "Pendente",
  SENT: "Enviada",
  DELIVERED: "Entregue",
  READ: "Lida",
  FAILED: "Falhou",
};

// ---------------------------------------------------------------------------
// Follow-ups (Sprint 4 - automação de retorno no WhatsApp)
// ---------------------------------------------------------------------------

export type FollowUpStatus = "PENDING" | "PROCESSING" | "SENT" | "CANCELLED" | "FAILED";

export type FollowUpAction = "SEND_MESSAGE";

export type FollowUpCancellationReason = "USER" | "HUMAN_MODE" | "SUPERSEDED_BY_NEW_MESSAGE";

export type FollowUp = {
  id: string;
  conversationId: string;
  status: FollowUpStatus;
  actionType: FollowUpAction;
  actionContent: string | null;
  executeAt: string;
  attempts: number;
  lastError: string | null;
  resultText: string | null;
  cancelledAt: string | null;
  cancelledReason: FollowUpCancellationReason | null;
  createdAt: string;
  updatedAt: string;
};

export type FollowUpRequest = {
  conversationId: string;
  content: string;
  executeAt: string;
  idempotencyKey?: string;
};

export const FOLLOW_UP_STATUS_LABELS: Record<FollowUpStatus, string> = {
  PENDING: "Pendente",
  PROCESSING: "Processando",
  SENT: "Enviado",
  CANCELLED: "Cancelado",
  FAILED: "Falhou",
};

// Contatos ignorados pela IA (número pessoal compartilhado) ------------------

export interface IgnoredContact {
  id: string;
  companyId: string;
  phone: string;
  label: string | null;
  createdAt: string;
}

export interface IgnoredContactRequest {
  phone: string;
  label?: string;
}
