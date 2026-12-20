import { t } from "@/i18n";
import type { PageResponse } from "@/types/page";
// ---------------------------------------------------------------------------
// Domínio omnichannel (Sprint 16) — tipos espelhando as respostas da API.
// ---------------------------------------------------------------------------

export type ChannelType = "WHATSAPP" | "INSTAGRAM" | "EMAIL";

export type ChannelProvider =
  "EVOLUTION" | "META_CLOUD" | "META_INSTAGRAM" | "EMAIL_GMAIL" | "EMAIL_IMAP" | "FAKE";

export type ChannelStatus = "ACTIVE" | "INACTIVE" | "ERROR";

export type ConversationStatus = "OPEN" | "CLOSED";

/** Modo de atendimento (Sprint 3 - Human Takeover): AUTOMATIC = IA autônoma
 * habilitada; HUMAN = um humano assumiu e a IA está suspensa. */
export type ConversationMode = "AUTOMATIC" | "HUMAN";

export type MessageDirection = "INBOUND" | "OUTBOUND";

export type MessageStatus = "PENDING" | "SENT" | "DELIVERED" | "READ" | "FAILED";

export type MessageType = "TEXT" | "AUDIO" | "IMAGE" | "DOCUMENT";

export type MessageMedia = {
  fileName: string | null;
  mimeType: string | null;
  sizeBytes: number | null;
  status: "PENDING" | "STORED" | "TOO_LARGE" | "NO_SPACE" | "UNAVAILABLE";
};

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
  /** Tem token próprio (cifrado) ou referência legada. O valor nunca vem da API. */
  hasCredentials?: boolean;
  /** O token está cifrado no banco (formato novo). */
  encryptedCredentials?: boolean;
  /** Fluxo de atendimento do canal. */
  botFlowId?: string | null;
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
  /** Quem mandou a última mensagem; ausente em respostas antigas. */
  lastMessageDirection?: MessageDirection | null;
  lastMessageStatus?: MessageStatus | null;
  /** Fixada no topo da lista de quem consulta. */
  pinned?: boolean;
  /** Agente de IA que atende a conversa agora; null sem agente ligado. */
  agentName?: string | null;
} & ConversationInboxFields;

/** Nome curto do agente ("Ana - Recepção" → "Ana"); sem agente, "IA". */
export function agentLabel(name?: string | null): string {
  const trimmed = name?.trim();
  if (!trimmed) return "IA";
  const cut = trimmed.split(/\s[·\-–—]\s/)[0]?.trim();
  return cut || trimmed;
}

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
  /** Ausente quando a conversa não tem prazo. */
  sla?: ConversationSla | null;
  /** Só nos canais oficiais. */
  window?: MessageWindow | null;
};

/** Janela de 24h; `expiresAt` null = o cliente ainda não escreveu. */
export type MessageWindow = { expiresAt: string | null };

export type ScheduleRecurrence = "ONCE" | "DAILY" | "WEEKLY" | "MONTHLY";
export type ScheduleHolidayRule = "SEND" | "NEXT_WORKDAY" | "SKIP";

export type ScheduleMessageRequest = {
  body: string;
  /** Horário de Brasília, sem fuso. */
  at: string;
  recurrence: ScheduleRecurrence;
  holidayRule: ScheduleHolidayRule;
};

export type ScheduledMessage = {
  id: string;
  body: string;
  recurrence: ScheduleRecurrence;
  holidayRule: ScheduleHolidayRule;
  nextRunAt: string | null;
  /** Não saiu e não será tentada de novo. */
  failed: boolean;
  lastError: string | null;
  createdByName: string | null;
};

/** Prazos do protocolo aberto. */
export type ConversationSla = {
  firstRespondedAt: string | null;
  firstAttentionAt: string | null;
  firstCriticalAt: string | null;
  resolutionAttentionAt: string | null;
  resolutionCriticalAt: string | null;
  /** Contagem parada (em espera ou com o assistente). */
  paused: boolean;
};

/** Prazos de um setor; sem setor, o padrão da empresa. */
export type SlaPolicy = {
  queueId: string | null;
  enabled: boolean;
  firstAttentionMinutes: number | null;
  firstCriticalMinutes: number | null;
  resolutionAttentionMinutes: number | null;
  resolutionCriticalMinutes: number | null;
  businessHours: boolean;
  /** "08:00" */
  workStart: string;
  workEnd: string;
  /** 1 = segunda … 7 = domingo. */
  workDays: number[];
  countWithAssistant: boolean;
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
  media?: MessageMedia | null;
};

/** Modelo aprovado pela Meta, pronto para enviar. */
export type ApprovedTemplate = {
  id: string;
  name: string;
  language: string;
  category: string | null;
  body: string;
  variables: string[];
};

/** `state` nulo = a lista do canal nunca foi atualizada. */
export type TemplateSyncStatus = {
  state: "REQUESTED" | "DONE" | "FAILED" | null;
  finishedAt: string | null;
  error: string | null;
};

/** Modelo escolhido e o que foi escrito em cada campo, na ordem. */
export type TemplateChoice = { templateId: string; values: string[] };

export type StartConversationRequest = {
  channelId: string;
  contactId?: string;
  phone?: string;
  body?: string;
} & Partial<TemplateChoice>;

/** Resultado da pesquisa dentro da conversa. */
export type MessageSearchResult = {
  id: string;
  createdAt: string;
  /** Quantas mensagens são mais novas que ela. */
  position: number;
};

export type ConversationDetail = {
  id: string;
  /** Agente de IA que atende a conversa agora; null sem agente ligado. */
  agentName?: string | null;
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
  /** Token em texto puro: o backend cifra e nunca devolve. Vazio mantém o atual. */
  credentials?: string;
  botFlowId?: string | null;
  email?: EmailChannelSettings;
};

/** Conta de e-mail do canal. No Gmail, servidores e portas são fixos. */
export type EmailChannelSettings = {
  address: string;
  username?: string;
  password?: string;
  imapHost?: string;
  imapPort?: number;
  smtpHost?: string;
  smtpPort?: number;
  smtpSsl?: boolean;
  /** true: esta conta passa a enviar convites e formulários. */
  useForSystemMail?: boolean;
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

/** Pessoa da equipe que pode receber uma conversa. */
export type InboxAgent = { id: string; name: string };

export type ConversationEventType =
  | "TICKET_OPENED"
  | "STARTED"
  | "ACCEPTED"
  | "ASSIGNED"
  | "UNASSIGNED"
  | "RETURNED_TO_ASSISTANT"
  | "SECTOR_CHANGED"
  | "SNOOZED"
  | "SET_PENDING"
  | "MARKED_UNREAD"
  | "RESOLVED"
  | "DEADLINE_ATTENTION"
  | "DEADLINE_CRITICAL"
  | "MESSAGE_SCHEDULED"
  | "SCHEDULE_CANCELED"
  | "SCHEDULE_FAILED"
  | "AI_RESTARTED"
  | "FLOW_STARTED"
  | "FLOW_FINISHED"
  | "FLOW_STOPPED";

/** Registro do que aconteceu na conversa. */
export type ConversationEvent = {
  id: string;
  type: ConversationEventType;
  actorId: string | null;
  /** null = o próprio sistema. */
  actorName: string | null;
  /** Nome de quem recebeu, setor ou prazo, conforme o tipo. */
  detail: string | null;
  createdAt: string;
};

/** Mudanças simples da conversa, sem tela própria. */
export type ConversationAction =
  | { type: "assign"; userId: string }
  | { type: "unassign" }
  | { type: "pending" }
  | { type: "unread" }
  | { type: "restart-ai" };

/** Motivo de finalização. */
export type CloseReason = { id: string; name: string };

export type ResolveRequest = { closeReasonId?: string; note?: string };

/** Protocolo: um ciclo de atendimento. closedAt null = em andamento. */
export type Ticket = {
  id: string;
  number: number;
  openedAt: string;
  closedAt: string | null;
  closeReason: string | null;
  closeNote: string | null;
  closedByName: string | null;
  firstRespondedAt: string | null;
  /** 0 = no prazo, 1 = atenção, 2 = crítico. */
  firstLevel: number;
  resolutionLevel: number;
};

/** Abre uma conexão em tempo real; cada tópico só aceita quem tem a permissão dele. */
export type RealtimeTicket = { ticket: string; inboxTopic: string; teamChatTopic: string };

/** Aviso em tempo real. Sem conversationId, a mudança não diz de qual conversa é. */
export type InboxRealtimeEvent = {
  type: "message.new" | "message.status" | "conversation.updated";
  conversationId?: string;
};

/** Anotação da equipe: nunca é enviada ao cliente. */
export type ConversationNote = {
  id: string;
  body: string;
  authorName: string | null;
  createdAt: string;
  canDelete: boolean;
};

/** Atalho de mensagem; shortcut sem a barra. */
export type QuickReply = { id: string; shortcut: string; body: string };

export type QuickReplyRequest = { shortcut: string; body: string };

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
} & InboxExtraFilters;

/** Filtros do painel Filtrar. Datas no formato "2026-12-10". */
export type InboxExtraFilters = {
  assigneeId?: string;
  group?: boolean;
  unreadOnly?: boolean;
  lastFrom?: string;
  lastTo?: string;
  window?: "OPEN" | "CLOSING" | "CLOSED";
  /** Etiqueta do cliente. */
  tagId?: string;
};

export type MessageSearchParams = {
  q: string;
  from?: string;
  to?: string;
  channelType?: ChannelType;
  queueId?: string;
};

/** Mensagem encontrada na busca em todas as conversas. */
export type InboxMessageHit = {
  messageId: string;
  body: string;
  direction: MessageDirection;
  createdAt: string;
  /** Quantas mensagens da conversa são mais novas. */
  position: number;
  conversation: Conversation;
};

export type BulkAction =
  "ASSIGN" | "UNASSIGN" | "PENDING" | "SECTOR" | "READ" | "UNREAD" | "RESOLVE";

export type BulkRequest = {
  conversationIds: string[];
  action: BulkAction;
  userId?: string;
  queueId?: string;
  closeReasonId?: string;
};

export type BulkResult = {
  succeeded: string[];
  failed: { conversationId: string; message: string }[];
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
  EMAIL_GMAIL: "Gmail (senha de app)",
  EMAIL_IMAP: "E-mail IMAP/SMTP",
  FAKE: "Fake (desenvolvimento)",
};

export const CONVERSATION_STATUS_LABELS: Record<ConversationStatus, string> = {
  OPEN: t("conv.state.open"),
  CLOSED: t("conv.state.closed"),
};

export const CONVERSATION_MODE_LABELS: Record<ConversationMode, string> = {
  AUTOMATIC: t("conv.mode.automatic"),
  HUMAN: t("conv.mode.human"),
};

export const INBOX_TAB_LABELS: Record<ConversationQueueState, string> = {
  MINE: t("inbox.tab.mine"),
  PENDING: t("inbox.tab.pending"),
  AI: t("inbox.tab.ai"),
  SNOOZED: t("inbox.tab.snoozed"),
  RESOLVED: t("inbox.tab.resolved"),
  ALL: t("inbox.tab.all"),
};

export const MESSAGE_ORIGIN_LABELS: Record<MessageOrigin, string> = {
  CONTACT: t("conv.origin.contact"),
  AGENT: t("conv.origin.agent"),
  AI: t("conv.badge.ai"),
  FLOW: t("conv.badge.flow"),
  SYSTEM: t("conv.origin.system"),
};

export const MESSAGE_STATUS_LABELS: Record<MessageStatus, string> = {
  PENDING: t("msg.status.pending"),
  SENT: t("msg.status.sent"),
  DELIVERED: t("msg.status.delivered"),
  READ: t("msg.status.read"),
  FAILED: t("msg.status.failed"),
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
  PENDING: t("followup.status.pending"),
  PROCESSING: t("followup.status.processing"),
  SENT: t("followup.status.sent"),
  CANCELLED: t("followup.status.cancelled"),
  FAILED: t("followup.status.failed"),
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

// Painel ao vivo --------------------------------------------------------------

export type PresenceState = "ONLINE" | "PAUSED" | "OFFLINE";

export type MonitorSummary = {
  waiting: number;
  overdue: number;
  windowClosing: number;
  customerWaiting: number;
  answered: number;
  longestWaitSince: string | null;
  resolvedToday: number;
  /** null = nada para medir hoje. */
  averageWaitSeconds: number | null;
  averageHandleSeconds: number | null;
  messagesLastHour: number;
  online: number;
  paused: number;
};

export type MonitorAgent = {
  userId: string;
  name: string | null;
  presence: PresenceState;
  conversations: Conversation[];
};

export type MonitorBoard = { queue: Conversation[]; agents: MonitorAgent[]; truncated: boolean };

export type MonitorArrival = {
  conversationId: string;
  number: number;
  openedAt: string;
  contactName: string | null;
  externalPhone: string;
  channelName: string | null;
  queueName: string | null;
  assigneeName: string | null;
  firstRespondedAt: string | null;
  closedAt: string | null;
};
