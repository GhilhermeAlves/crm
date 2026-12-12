import type { LeadSource, LeadStatus } from "@/features/sales/leads/types/lead.types";

export type OpportunityStatus = "OPEN" | "WON" | "LOST";

export type Pipeline = {
  id: string;
  companyId: string;
  name: string;
  description: string | null;
  active: boolean;
  stages: Stage[];
  createdAt: string;
  updatedAt: string;
  /** Como o pipeline aparece; ausente em respostas antigas = padrão. */
  display?: PipelineDisplay;
};

export type PipelineKind = "SALES" | "MANAGEMENT";

export type PipelineDisplay = {
  groupName: string | null;
  kind: PipelineKind;
  /** Nome do item no singular e plural; nulos = "negócio" / "negócios". */
  itemLabel: string | null;
  itemPlural: string | null;
  showWon: boolean;
  wonName: string | null;
  wonColor: string | null;
  showLost: boolean;
  lostName: string | null;
  lostColor: string | null;
};

export type Stage = {
  id: string;
  pipelineId: string;
  name: string;
  color: string | null;
  order: number;
  probability: number;
  createdAt: string;
  updatedAt: string | null;
};

export type Opportunity = {
  id: string;
  companyId: string;
  title: string;
  /** Vazio = "Sem dados". */
  value: number | null;
  contactId: string;
  pipelineId: string;
  stageId: string;
  stageName: string | null;
  probability: number;
  assignedTo: string | null;
  expectedCloseDate: string | null;
  status: OpportunityStatus;
  wonAt: string | null;
  lostAt: string | null;
  lossReason: string | null;
  notes: string | null;
  createdAt: string;
  updatedAt: string;
};

export type OpportunityHistory = {
  id: string;
  opportunityId: string;
  fromStageId: string | null;
  toStageId: string;
  changedBy: string | null;
  changedAt: string;
  note: string | null;
};

export type StageMetric = {
  stageId: string;
  stageName: string;
  count: number;
  value: number;
};

export type PipelineMetrics = {
  pipelineId: string;
  openCount: number;
  wonCount: number;
  lostCount: number;
  totalValue: number;
  wonValue: number;
  lostValue: number;
  winRate: number;
  averageCycleDays: number | null;
  forecast: number;
  byStage: StageMetric[];
};

export type StageTemplate = { name: string; color?: string | null; probability: number };

export type CreatePipelineRequest = {
  name: string;
  description?: string;
  /** Etapas de um modelo pronto; sem elas o funil nasce com as etapas padrão. */
  stages?: StageTemplate[];
  display?: PipelineDisplay;
};

export type CreateOpportunityRequest = {
  title: string;
  value: number | null;
  contactId: string;
  assignedTo?: string;
  expectedCloseDate?: string;
  notes?: string;
};

export type UpdateOpportunityRequest = {
  title?: string;
  value?: number;
  /** Deixa o negócio sem valor. */
  clearValue?: boolean;
  assignedTo?: string;
  expectedCloseDate?: string;
  notes?: string;
};

/** Cartão do quadro. stale = passou do prazo da etapa. */
export type BoardCard = {
  id: string;
  number: number | null;
  title: string;
  value: number | null;
  status: OpportunityStatus;
  stageId: string;
  contactId: string;
  contactName: string | null;
  assignedTo: string | null;
  assigneeName: string | null;
  expectedCloseDate: string | null;
  stageEnteredAt: string;
  closedAt: string | null;
  createdAt: string;
  stale: boolean;
  /** Motivo do ganho ou da perda. */
  reason: string | null;
  /** Última mensagem do cliente e a última nossa, em qualquer conversa do contato. */
  lastInboundAt?: string | null;
  lastOutboundAt?: string | null;
  avatarUrl?: string | null;
};

/** key: id da etapa, "WON" ou "LOST". Os totais contam a coluna inteira. */
export type BoardColumn = {
  key: string;
  stageId: string | null;
  name: string | null;
  color: string | null;
  probability: number | null;
  total: number;
  value: number;
  stale: number;
  cards: BoardCard[];
};

export type Board = { columns: BoardColumn[] };

export type BoardSort = "POSITION" | "STAGE_AGE" | "VALUE" | "NEWEST" | "CLOSE_DATE";

export type BoardFilters = {
  q?: string;
  assignedTo?: string;
  unassigned?: boolean;
  stale?: boolean;
  from?: string;
  to?: string;
  sort: BoardSort;
};

export type MoveTarget = { stageId: string; fromStageId?: string; afterId?: string };

/** staleDays: nulo na etapa usa o do funil; zero desliga. Sem id, a etapa é nova. */
export type StageSettings = {
  id: string | null;
  name: string;
  color: string | null;
  probability: number;
  staleDays: number | null;
};

export type PipelineSettings = { name: string; staleDays: number | null; stages: StageSettings[] };

export type ReasonKind = "WON" | "LOST";

export type OpportunityReason = { id: string; name: string };

/** Ganhar ou perder: motivo da lista, observação ou os dois. */
export type Conclusion = { kind: ReasonKind; id: string; reasonId?: string; note?: string };

export type OpportunityEventType =
  | "CREATED"
  | "STAGE"
  | "TITLE"
  | "VALUE"
  | "ASSIGNEE"
  | "CLOSE_DATE"
  | "ITEM"
  | "STEP"
  | "WON"
  | "LOST"
  | "REOPENED";

export type OpportunityEvent = {
  id: string;
  type: OpportunityEventType;
  from: string | null;
  to: string | null;
  note: string | null;
  actorName: string | null;
  createdAt: string;
};

export type EntryRule = {
  enabled: boolean;
  target: "LEAD" | "OPPORTUNITY";
  /** Vazio = todos os canais. */
  channelIds: string[];
  onlyNew: boolean;
  repeatDays: number;
  defaultValue: number | null;
  assignedTo: string | null;
};

export type EntryRuleResponse = { rule: EntryRule; channels: { id: string; name: string }[] };

export type NewLead = {
  id: string;
  contactId: string;
  contactName: string | null;
  phone: string | null;
  status: LeadStatus;
  source: LeadSource;
  channelName: string | null;
  assigneeName: string | null;
  notes: string | null;
  createdAt: string;
  /** Foto do perfil e a última mensagem da conversa. */
  avatarUrl?: string | null;
  lastMessage?: string | null;
  lastMessageAt?: string | null;
};

export type NewLeads = { total: number; leads: NewLead[] };

export type TrailStage = {
  id: string;
  name: string;
  color: string | null;
  probability: number;
  enteredAt: string | null;
};

export type OpportunityItem = {
  id: string;
  catalogItemId: string | null;
  name: string;
  quantity: number;
  unitPrice: number;
  total: number;
};

export type OpportunityDetails = {
  opportunity: Opportunity;
  summary: {
    number: number | null;
    pipelineName: string;
    contactName: string | null;
    assigneeName: string | null;
    stageEnteredAt: string;
  };
  stages: TrailStage[];
  items: OpportunityItem[];
  /** Só vem para quem pode ver o Atendimento. */
  conversationId: string | null;
};

export type ItemChange =
  | { type: "add"; catalogItemId: string; quantity: number; unitPrice?: number }
  | { type: "update"; id: string; quantity: number; unitPrice: number }
  | { type: "remove"; id: string };
