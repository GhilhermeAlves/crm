/** Contratos de /api/v1/ai/assistant (abas Hoje, Para crescer e Relatório). */

export type AssistantCard = {
  key: string;
  title: string;
  description: string;
  actionLabel: string;
  actionRoute: string;
  /** Pergunta pronta para "Perguntar ao assistente". */
  question: string;
};

export type AssistantChange = { key: string; text: string; percent: number; improved: boolean };

export type AssistantSetupStep = { key: string; label: string; route: string; done: boolean };

export type AssistantToday = {
  date: string;
  steps: AssistantSetupStep[];
  cards: AssistantCard[];
  changes: AssistantChange[];
};

/** SNOOZE = "Agora não" (24 h); MUTE = "Não sugerir isso"; DISMISS = "Dispensar" (7 dias). */
export type DismissKind = "SNOOZE" | "MUTE" | "DISMISS";

export type ReportPeriod = "WEEK" | "MONTH";

export type StageDeals = {
  pipeline: string;
  stage: string;
  open: number;
  openValue: number;
  stale: number;
  staleValue: number;
};

/** Bloco nulo = a pessoa não tem permissão para vê-lo. */
export type AssistantReport = {
  from: string;
  to: string;
  latest: boolean;
  answered: { current: number; previous: number; percent: number | null } | null;
  resumedDeals: number | null;
  agent: { conversations: number; resolved: number; handedOff: number } | null;
  taughtAnswers: number | null;
  actions: { tasks: number; scheduled: number; rescheduled: number };
  deals: StageDeals[] | null;
  openQuestions: { id: string; question: string; createdAt: string }[] | null;
};

export type QuestionFilter = "ALL" | "UNANSWERED" | "DISLIKED";

export type AskedQuestion = {
  id: string;
  conversationId: string;
  question: string;
  askedAt: string;
  unanswered: boolean;
  feedback: "LIKE" | "DISLIKE" | null;
};

export type HistorySuggestion = { id: string; question: string; answer: string };

export type AssistantHistory = {
  conversations: number;
  sampleDays: number;
  estimatedCostBrl: number | null;
  /** Nulo = carteira sem limite configurado. */
  creditBrl: number | null;
  enoughCredit: boolean;
  consents: {
    id: string;
    userName: string | null;
    conversationsRead: number;
    costBrl: number | null;
    status: "RUNNING" | "DONE" | "FAILED";
    createdAt: string;
  }[];
  suggestions: HistorySuggestion[];
};
