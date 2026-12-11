import { t } from "@/i18n";

export type TaskStatus = "PENDING" | "IN_PROGRESS" | "COMPLETED" | "CANCELLED";
export type TaskPriority = "LOW" | "MEDIUM" | "HIGH";
export type TaskType = "INTERNAL" | "CALL" | "MESSAGE" | "MEETING" | "PROPOSAL";
/** Listas da tela; uma atividade aberta está em exatamente uma das três primeiras. */
export type TaskBucket = "OVERDUE" | "TODAY" | "UPCOMING" | "DONE";

export type TaskBoardFilter = { mine?: boolean; assigneeId?: string; type?: TaskType };

export type TaskBoardItem = {
  id: string;
  title: string;
  description: string | null;
  type: TaskType;
  priority: TaskPriority;
  status: TaskStatus;
  dueAt: string | null;
  completedAt: string | null;
  contactId: string | null;
  contactName: string | null;
  assigneeId: string | null;
  assigneeName: string | null;
  conversationId: string | null;
  opportunityId: string | null;
};

export type TaskBoard = {
  counts: { overdue: number; today: number; upcoming: number };
  items: TaskBoardItem[];
};

/** Visão do time; null = sem permissão para ver. */
export type TaskSummary = {
  members: {
    userId: string | null;
    name: string | null;
    overdue: number;
    today: number;
    upcoming: number;
  }[];
  waitingCustomers: number | null;
  stalledDeals: number | null;
};

export type Task = {
  id: string;
  companyId: string;
  contactId: string | null;
  opportunityId: string | null;
  title: string;
  description: string | null;
  assigneeId: string | null;
  dueAt: string | null;
  priority: TaskPriority;
  status: TaskStatus;
  completedAt: string | null;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
};

export type CreateTaskRequest = {
  contactId?: string;
  opportunityId?: string;
  title: string;
  description?: string;
  assigneeId?: string;
  dueAt?: string;
  priority?: TaskPriority;
  type?: TaskType;
  conversationId?: string;
};

export type UpdateTaskRequest = {
  title?: string;
  description?: string;
  assigneeId?: string;
  dueAt?: string;
  priority?: TaskPriority;
  contactId?: string;
  opportunityId?: string;
};

export const TASK_TYPE_LABELS: Record<TaskType, string> = {
  INTERNAL: t("task.type.internal"),
  CALL: t("task.type.call"),
  MESSAGE: t("task.type.message"),
  MEETING: t("task.type.meeting"),
  PROPOSAL: t("task.type.proposal"),
};

export const TASK_STATUS_LABELS: Record<TaskStatus, string> = {
  PENDING: "Pendente",
  IN_PROGRESS: "Em andamento",
  COMPLETED: "Concluída",
  CANCELLED: "Cancelada",
};

export const TASK_PRIORITY_LABELS: Record<TaskPriority, string> = {
  LOW: "Baixa",
  MEDIUM: "Média",
  HIGH: "Alta",
};
