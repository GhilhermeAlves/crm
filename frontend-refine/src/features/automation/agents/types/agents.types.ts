/** Contratos REST dos agentes de IA, IAs prontas e base de conhecimento (Fase 3). */

export type AgentCategory =
  "VENDAS" | "AGENDA" | "COBRANCA" | "ATENDIMENTO" | "POS_VENDA" | "EMAIL";
export type AvatarCategory = "PESSOAS" | "ILUSTRADO" | "ROBOS" | "EMOJIS";

export type AgentChannel = {
  id: string;
  name: string;
  externalId: string | null;
  status: string;
  type: string;
  agentProfileId: string | null;
};

export type AgentProfile = {
  id: string;
  name: string;
  description: string | null;
  persona: string | null;
  objective: string | null;
  tone: string | null;
  instructions: string | null;
  avatarCategory: AvatarCategory;
  avatarId: string | null;
  category: AgentCategory;
  rulesConversation: string[];
  rulesSystem: string[];
  rulesVoice: string[];
  voiceEnabled: boolean;
  nextAgentProfileId: string | null;
  templateCode: string | null;
  active: boolean;
  isDefault: boolean;
  channels: AgentChannel[];
  createdAt: string | null;
  updatedAt: string | null;
  /** Fase 3.1: configuração completa (nula em agentes sem a V203). */
  settings: AgentSettings | null;
  conversations30d: number;
  resolvedByAi: number;
};

export type AgentProfileRequest = {
  name: string;
  description?: string | null;
  persona?: string | null;
  objective?: string | null;
  tone?: string | null;
  instructions?: string | null;
  avatarCategory?: AvatarCategory;
  avatarId?: string | null;
  category?: AgentCategory;
  rulesConversation?: string[];
  rulesSystem?: string[];
  rulesVoice?: string[];
  voiceEnabled?: boolean;
  nextAgentProfileId?: string | null;
  active?: boolean;
  settings?: AgentSettings | null;
};

export type AgentsOverview = {
  totalAgents: number;
  activeAgents: number;
  conversationsLast30Days: number;
  agents: AgentProfile[];
  channels: AgentChannel[];
};

export type TemplateStatus = "PRONTA_PARA_USO" | "FALTA_CONECTAR";

export type AgentTemplate = {
  code: string;
  name: string;
  category: AgentCategory;
  description: string;
  avatarCategory: AvatarCategory;
  avatarId: string | null;
  status: TemplateStatus;
  dependencies: { code: string; label: string; connected: boolean }[];
  rulesConversation: string[];
  rulesSystem: string[];
  rulesVoice: string[];
  exampleConversation: { from: "CLIENTE" | "IA"; text: string }[];
  nextTemplateCode: string | null;
  nextTemplateName: string | null;
};

export type KnowledgeSourceType = "TEXT" | "FAQ" | "FILE" | "SITE" | "YOUTUBE";

export type KnowledgeDocument = {
  id: string;
  agentProfileId: string | null;
  title: string;
  content: string;
  sourceType: KnowledgeSourceType;
  active: boolean;
  createdAt: string | null;
  topicId: string | null;
  sourceUrl: string | null;
  processingStatus: "PROCESSING" | "READY" | "ERROR";
};

/** Pergunta e resposta sugeridas pela IA a partir de um documento (ainda não gravadas). */
export type FaqSuggestion = { question: string; answer: string };

/** `partial`: o documento é maior que o trecho lido para gerar as sugestões. */
export type FaqSuggestions = { items: FaqSuggestion[]; partial: boolean };

export type KnowledgeDocumentRequest = {
  title: string;
  content: string;
  sourceType?: KnowledgeSourceType;
  agentProfileId?: string | null;
  active?: boolean;
  topicId?: string | null;
};

export type UnansweredStatus = "OPEN" | "ANSWERED" | "IGNORED";

export type UnansweredQuestion = {
  id: string;
  agentProfileId: string | null;
  conversationId: string | null;
  questionText: string;
  answerText: string | null;
  status: UnansweredStatus;
  createdAt: string | null;
};

export const CATEGORY_LABELS: Record<AgentCategory, string> = {
  VENDAS: "Vendas",
  AGENDA: "Agenda",
  COBRANCA: "Cobrança",
  ATENDIMENTO: "Atendimento",
  POS_VENDA: "Pós-venda",
  EMAIL: "E-mail",
};

// ---------------------------------------------------------------- Fase 3.1

export type AgentStatus = "LIGADO" | "SO_EM_FLUXOS" | "PAUSADO" | "RASCUNHO";
export type ToneOfVoice = "AMIGAVEL" | "FORMAL" | "DIVERTIDO" | "OBJETIVO";
export type ResponseLength = "CURTAS" | "EQUILIBRADAS" | "DETALHADAS";
export type LanguageMode = "SEGUIR_CANAL" | "DETECTAR_AUTO";
export type BusinessHoursMode = "QUALQUER_HORA" | "HORARIO_COMERCIAL_CONTA";
export type OutOfHoursAction = "AVISAR" | "TRANSFERIR" | "IGNORAR";

export type BehaviorFlags = {
  useEmojis: boolean;
  handoffOnUnknown: boolean;
  canSchedule: boolean;
  debounceMessages: boolean;
  understandAudio: boolean;
  replyWithAudio: boolean;
};

export type AgentIntent = {
  name: string;
  description: string | null;
  examples: string[];
  action: string | null;
};

export type AgentSettings = {
  status: AgentStatus;
  avatarUrl: string | null;
  modelName: string;
  temperature: number;
  greetingMessage: string | null;
  toneOfVoice: ToneOfVoice;
  responseLength: ResponseLength;
  languageMode: LanguageMode;
  memoryWindow: 10 | 20 | 40;
  behaviorFlags: BehaviorFlags;
  businessHoursMode: BusinessHoursMode;
  outOfHoursAction: OutOfHoursAction;
  typingWaitSeconds: number | null;
  forbiddenTopics: string[];
  maxFallbackAttempts: number | null;
  lastTestedAt: string | null;
  shadowModeEnabled: boolean;
  voiceName: string;
  answerCalls: boolean;
  callVoice: string;
  callPace: string;
  intents: AgentIntent[];
  connectedAppCategories: string[];
};

export const DEFAULT_SETTINGS: AgentSettings = {
  status: "RASCUNHO",
  avatarUrl: null,
  modelName: "gpt-4o-mini",
  temperature: 0.5,
  greetingMessage: null,
  toneOfVoice: "AMIGAVEL",
  responseLength: "EQUILIBRADAS",
  languageMode: "SEGUIR_CANAL",
  memoryWindow: 20,
  behaviorFlags: {
    useEmojis: false,
    handoffOnUnknown: true,
    canSchedule: false,
    debounceMessages: true,
    understandAudio: true,
    replyWithAudio: false,
  },
  businessHoursMode: "QUALQUER_HORA",
  outOfHoursAction: "AVISAR",
  typingWaitSeconds: null,
  forbiddenTopics: [],
  maxFallbackAttempts: null,
  lastTestedAt: null,
  shadowModeEnabled: false,
  voiceName: "coral",
  answerCalls: false,
  callVoice: "marin",
  callPace: "normal",
  intents: [],
  connectedAppCategories: [],
};

export const STATUS_LABELS: Record<AgentStatus, string> = {
  LIGADO: "Ligado",
  SO_EM_FLUXOS: "Só em fluxos",
  PAUSADO: "Pausado",
  RASCUNHO: "Rascunho",
};

export const MODELS = ["gpt-4o-mini", "gpt-4.1-mini", "gpt-4o", "gpt-4.1"] as const;
export const MAX_FORBIDDEN_TOPICS = 20;

export type ReadinessItem = { code: string; label: string; ok: boolean };
export type Readiness = {
  readinessPercent: number;
  blockers: ReadinessItem[];
  recommendations: ReadinessItem[];
};

export type AgentVersion = {
  id: string;
  versionNumber: number;
  createdBy: string | null;
  createdAt: string | null;
  snapshot: Record<string, unknown>;
};

export type SuiteConversation = {
  conversationId: string;
  contactName: string | null;
  phone: string | null;
  lastMessageAt: string | null;
};

/** Trecho da base de conhecimento que foi para o prompt da resposta do teste. */
export type KnowledgeSource = { title: string; content: string };

export type SuiteMessageResult = {
  customerText: string;
  previousReply: string | null;
  newReply: string;
  sources?: KnowledgeSource[];
};

export type SuiteRunResult = {
  conversations: { conversationId: string; messages: SuiteMessageResult[]; error: string | null }[];
  ranAt: string;
};

export type ShadowLog = {
  id: string;
  conversationId: string | null;
  suggestedReply: string;
  humanReply: string | null;
  createdAt: string | null;
};

export type KnowledgeTopic = {
  id: string;
  agentProfileId: string | null;
  name: string;
  createdAt: string | null;
};

export type AppCategory = {
  code: string;
  label: string;
  description: string;
  neverDo: string[];
};

export type SandboxMessage = { role: "user" | "assistant"; content: string };

export type SandboxReply = { reply: string; testedAt: string; sources?: KnowledgeSource[] };

/** Arquivo de exportação/importação "sender.agent" versão 1. */
export type SenderAgentFile = {
  format: "sender.agent";
  version: 1;
  exportedAt: string;
  agent: Record<string, unknown> & { name: string };
  references: Record<string, unknown>;
  intentsWithSecretHeaders: unknown[];
};
