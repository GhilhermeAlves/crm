/**
 * Tipos do Assistente de IA (AI-04). Espelham o contrato REST do backend
 * (POST /api/v1/ai/chat + histórico de conversas). O frontend NUNCA envia
 * userId/companyId/permissions/tenantId como autoridade - o backend resolve
 * essas informações do usuário autenticado.
 */

/** Papéis exibidos no chat (o backend também persiste system/tool internamente). */
export type AiChatRole = "user" | "assistant";

/** Tipos de registro que o Context Engine (AI-02) é capaz de resolver. */
export type AiRecordType = "CUSTOMER" | "CONTACT" | "OPPORTUNITY" | "ACTIVITY" | "TASK";

/**
 * Contexto de aplicação enviado ao backend como DICA de onde o usuário está.
 * Nunca carrega identidade/permissões - somente tela, rota e registro em foco.
 */
export type AiContextPayload = {
  screen?: string | null;
  route?: string | null;
  recordType?: AiRecordType | null;
  recordId?: string | null;
};

/** Payload de POST /api/v1/ai/chat. conversationId null cria uma nova conversa. */
export type AiChatRequest = {
  message: string;
  conversationId?: string | null;
  context?: AiContextPayload | null;
  /** PDF ou imagem para o Léo ler junto com a pergunta (vai por /ai/chat/file). */
  file?: File | null;
};

/** Resposta de POST /api/v1/ai/chat. */
export type AiChatResponse = {
  conversationId: string;
  message: string;
  provider: string;
  /** Propostas de escrita criadas nesta chamada (AI-05). Vazio em mensagens normais. */
  actions?: AiAction[];
};

/** Conversa do assistente (GET /api/v1/ai/conversations). */
export type AiConversation = {
  id: string;
  title: string;
  screen: string | null;
  recordId: string | null;
  createdAt: string;
  updatedAt: string;
};

/** Mensagem de uma conversa (GET /api/v1/ai/conversations/{id}/messages). */
export type AiMessage = {
  id: string;
  conversationId: string;
  role: AiChatRole;
  content: string;
  createdAt: string;
};

/** Estados obrigatórios da UX do chat (AI-04 §12). */
export type AiChatState = "idle" | "sending" | "processing" | "success" | "error";

/** Payload de POST /api/v1/ai/analyze (AI-06). O backend resolve identidade/
 * permissões/tenant do usuário autenticado; o frontend envia apenas a pergunta
 * e o contexto da tela/registro em foco (nunca companyId/userId/tenantId). */
export type AiAnalysisRequest = {
  question: string;
  context: AiContextPayload | null;
};

/** Fato derivado de dado REAL do CRM (AI-06). Montado pelo backend, nunca pelo
 * modelo. A ausência de um dado não vira fato. */
export type AiFact = {
  key: string;
  label: string;
  value: string;
  source: string;
};

/** Inferência da IA (AI-06): conclusão a partir dos fatos, estruturalmente
 * separada de {@link AiFact} — jamais apresentada como dado armazenado. */
export type AiInference = {
  key: string;
  text: string;
  confidence: number | null;
};

/** Recomendação / próxima melhor ação (AI-06). A IA NUNCA executa: é apenas
 * sugestão. Se futuramente executável, passa pela proposta/confirmação da
 * AI-05 (PROPOSED → CONFIRMED/CANCELLED). */
export type AiRecommendation = {
  key: string;
  title: string;
  description: string | null;
  priority: number | null;
  justification: string | null;
  action: string | null;
};

/** Resposta de POST /api/v1/ai/analyze (AI-06). Separa inequivocamente resumo,
 * fatos, inferências e recomendações. */
export type AiAnalysisResponse = {
  summary: string;
  facts: AiFact[];
  inferences: AiInference[];
  recommendations: AiRecommendation[];
};

/** Ciclo de vida de uma acao de escrita do assistente (AI-05). */
export type AiActionStatus =
  "PROPOSED" | "CONFIRMED" | "EXECUTING" | "EXECUTED" | "FAILED" | "CANCELLED";

/**
 * Configuração do agente de IA (Sprint 3 - AgentConfig Administrativo).
 * Espelha AgentConfigResponse do backend. {@code id} é null quando a empresa
 * ainda não configurou nada (safe defaults exibidos na tela de Admin).
 */
export type AgentConfig = {
  id: string | null;
  aiEnabled: boolean;
  allowAutoReply: boolean;
  systemPrompt: string | null;
  model: string | null;
  temperature: number | null;
  maxTokens: number | null;
  cooldownMinutes: number;
  maxChars: number;
  updatedAt: string | null;
  voiceReplyMode: VoiceReplyMode;
  /** V088 — Identidade (quem o agente é). */
  identity?: AgentIdentity;
  /** V088 — Comportamento (como o agente age). */
  behavior?: AgentBehavior;
  conversation?: {
    cooldownMinutes: number;
    maxChars: number;
    voiceReplyMode: VoiceReplyMode;
    memory: { enabled: boolean };
  };
  tools?: { humanTransferEnabled: boolean };
  /** true enquanto o runtime ainda usa o prompt legado (sem identidade/comportamento). */
  usesLegacyPrompt?: boolean;
};

export type AgentIdentity = {
  name: string | null;
  description: string | null;
  persona: string | null;
};

export type AgentBehavior = {
  objective: string | null;
  tone: string | null;
  rules: string[];
  instructions: string[];
};

/** Quando o agente responde com nota de voz: nunca, só se o paciente mandou áudio, ou sempre. */
export type VoiceReplyMode = "NEVER" | "MIRROR" | "ALWAYS";

/** Payload de PUT /api/v1/ai/agent-config (Sprint 3-A). */
export type AgentConfigRequest = {
  aiEnabled: boolean;
  allowAutoReply: boolean;
  systemPrompt: string | null;
  model: string | null;
  temperature: number | null;
  maxTokens: number | null;
  cooldownMinutes: number;
  maxChars: number;
  /** Opcional: ausente mantém o modo atual no backend. */
  voiceReplyMode?: VoiceReplyMode;
  /** Opcionais (V088): ausentes mantêm o valor atual no backend. */
  identity?: AgentIdentity;
  behavior?: AgentBehavior;
  memoryEnabled?: boolean;
  humanTransferEnabled?: boolean;
};

/** Carteira única de IA da empresa (GET /api/v1/ai/wallet). */
export type AiWallet = {
  companyId: string;
  availableBalanceBrl: number | null;
  monthlyAllowanceBrl: number | null;
  monthlySpentBrl: number;
  monthlyRemainingBrl: number | null;
  pipelineLimitBrl: number | null;
  pipelineSpentBrl: number;
  pipelineBlocked: boolean;
  hardBlockEnabled: boolean;
  todayCompanySpentBrl: number;
  todayUserSpentBrl: number;
};

/** Payload de PUT /api/v1/ai/wallet (campos nulos mantêm o valor atual). */
export type AiWalletUpdateRequest = {
  availableBalanceBrl?: number | null;
  monthlyAllowanceBrl?: number | null;
  pipelineLimitBrl?: number | null;
  hardBlockEnabled?: boolean;
};

export type AiInsightStatus = "OPEN" | "SNOOZED" | "MUTED" | "RESOLVED";
export type AiInsightSeverity = "INFO" | "WARNING" | "CRITICAL";

/** Insight proativo de operação (GET /api/v1/ai/insights). */
export type AiInsight = {
  id: string;
  type: string;
  severity: AiInsightSeverity;
  title: string;
  description: string | null;
  actionLabel: string | null;
  actionRoute: string | null;
  metadata: Record<string, unknown>;
  status: AiInsightStatus;
  snoozedUntil: string | null;
  muted: boolean;
  actionable: boolean;
  createdAt: string;
  updatedAt: string;
};

/** Relatório do dia gerado pelo Léo (POST /api/v1/ai/daily-report). */
export type AiDailyReport = {
  conversationId: string;
  report: string;
  provider: string;
  generatedAt: string;
};

/** Governança do copiloto (GET/PUT /api/v1/ai/governance). */
export type AiGovernance = {
  companyId: string;
  ratingEnabled: boolean;
  copilotExtraInstructions: string | null;
  updatedAt: string | null;
};

export type AiGovernanceRequest = {
  ratingEnabled: boolean;
  copilotExtraInstructions: string | null;
};

/** Avaliação do copiloto no fechamento (4 critérios, 1 a 5). */
export type AiConversationRatingRequest = {
  clarity: number;
  assertiveness: number;
  objectivity: number;
  helpfulness: number;
  comment?: string | null;
};

export type AiConversationRating = {
  id: string;
  conversationId: string;
  clarity: number;
  assertiveness: number;
  objectivity: number;
  helpfulness: number;
  average: number;
  comment: string | null;
  createdAt: string;
};

/**
 * Proposta de escrita do assistente (AI-05). Espelha AiActionResponse do
 * backend. Usada no cartao de confirmacao e na reconstrucao de historico.
 */
export type AiAction = {
  id: string;
  conversationId: string;
  tool: string;
  entityType: string | null;
  entityId: string | null;
  description: string | null;
  status: AiActionStatus;
  parameters: Record<string, unknown>;
  result: unknown;
  errorMessage: string | null;
  createdAt: string;
  updatedAt: string;
};
