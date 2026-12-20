import { z } from "zod";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { AI_EMAIL_TRIGGERS } from "../types/workflow.types";
import type {
  ConditionOperator,
  CreateWorkflowRequest,
  UpdateWorkflowRequest,
  Workflow,
  WorkflowActionType,
  WorkflowConditionInput,
} from "../types/workflow.types";

export const WORKFLOW_TRIGGERS = [
  "OPPORTUNITY_CREATED",
  "OPPORTUNITY_STAGE_CHANGED",
  "OPPORTUNITY_WON",
  "OPPORTUNITY_LOST",
  "TASK_CREATED",
  "TASK_COMPLETED",
  "ACTIVITY_CREATED",
  "WHATSAPP_MESSAGE_RECEIVED",
  "CONTACT_CREATED",
  "LEAD_STATUS_CHANGED",
  "CAMPAIGN_COMPLETED",
  "APPOINTMENT_NO_SHOW",
  "OPPORTUNITY_STALLED",
] as const;

export const CONDITION_OPERATORS = [
  "EQUALS",
  "NOT_EQUALS",
  "GREATER_THAN",
  "LESS_THAN",
  "GREATER_OR_EQUAL",
  "LESS_OR_EQUAL",
  "CONTAINS",
  "IS_NULL",
  "IS_NOT_NULL",
] as const;

export const WORKFLOW_ACTION_TYPES = [
  "CREATE_TASK",
  "CREATE_ACTIVITY",
  "SEND_NOTIFICATION",
  "EXECUTE_CAMPAIGN",
  "SEND_WHATSAPP_MESSAGE",
  "SEND_AI_EMAIL",
] as const;

export const TASK_PRIORITIES = ["LOW", "MEDIUM", "HIGH"] as const;

export const ACTIVITY_TYPES = [
  "CALL",
  "MEETING",
  "EMAIL",
  "MESSAGE",
  "NOTE",
  "PROPOSAL",
  "FOLLOW_UP",
  "OTHER",
] as const;

export const CONDITION_OPERATOR_LABELS: Record<string, string> = {
  EQUALS: "Igual a",
  NOT_EQUALS: "Diferente de",
  GREATER_THAN: "Maior que",
  LESS_THAN: "Menor que",
  GREATER_OR_EQUAL: "Maior ou igual",
  LESS_OR_EQUAL: "Menor ou igual",
  CONTAINS: "Contém",
  IS_NULL: "Está vazio",
  IS_NOT_NULL: "Não está vazio",
};

export const TASK_PRIORITY_LABELS: Record<string, string> = {
  LOW: "Baixa",
  MEDIUM: "Média",
  HIGH: "Alta",
};

export const ACTIVITY_TYPE_LABELS: Record<string, string> = {
  CALL: "Ligação",
  MEETING: "Reunião",
  EMAIL: "E-mail",
  MESSAGE: "Mensagem",
  NOTE: "Anotação",
  PROPOSAL: "Proposta",
  FOLLOW_UP: "Follow-up",
  OTHER: "Outro",
};

const conditionSchema = z.object({
  field: z.string().min(1, "Campo é obrigatório"),
  operator: z.enum(CONDITION_OPERATORS),
  value: z.string().min(1, "Valor é obrigatório"),
});

const actionSchema = z.object({
  actionType: z.enum(WORKFLOW_ACTION_TYPES),
  title: z.string().optional(),
  description: z.string().optional(),
  priority: z.enum(TASK_PRIORITIES).optional(),
  dueInDays: z.string().optional(),
  activityType: z.enum(ACTIVITY_TYPES).optional(),
  /** Tarefa: responsável; notificação: destinatário. Vazio na tarefa = herda do negócio. */
  userId: z.string().optional(),
  /** Notificação: texto; WhatsApp: mensagem com {{contato.nome}}. */
  message: z.string().optional(),
  campaignId: z.string().optional(),
  /** E-mail da IA: agente, objetivo, limites e quando a amostra foi gerada. */
  agentProfileId: z.string().optional(),
  objective: z.string().optional(),
  maxSends: z.string().optional(),
  everyHours: z.string().optional(),
  previewedAt: z.string().optional(),
});

export const workflowFormSchema = z
  .object({
    name: z
      .string()
      .min(1, "Nome é obrigatório")
      .max(120, "Nome deve ter no máximo 120 caracteres"),
    description: z.string().max(2000, "Descrição muito longa").optional(),
    trigger: z.enum(WORKFLOW_TRIGGERS),
    conditions: z.array(conditionSchema),
    actions: z.array(actionSchema).min(1, "Adicione pelo menos uma ação"),
    stalledAfterHours: z.string().optional(),
  })
  .superRefine((v, ctx) => {
    if (v.trigger === "OPPORTUNITY_STALLED") {
      const h = Number(v.stalledAfterHours);
      if (!v.stalledAfterHours || Number.isNaN(h) || h < 1 || h > 8760) {
        ctx.addIssue({
          code: "custom",
          path: ["stalledAfterHours"],
          message: "Informe de 1 a 8760 horas",
        });
      }
    }
    v.actions.forEach((a, i) => {
      if (a.actionType === "SEND_NOTIFICATION" && !a.userId) {
        ctx.addIssue({
          code: "custom",
          path: ["actions", i, "userId"],
          message: "Escolha o destinatário",
        });
      }
      if (a.actionType === "SEND_WHATSAPP_MESSAGE" && !a.message?.trim()) {
        ctx.addIssue({
          code: "custom",
          path: ["actions", i, "message"],
          message: "Escreva a mensagem",
        });
      }
      if (a.actionType === "SEND_AI_EMAIL") {
        if (!a.agentProfileId) {
          ctx.addIssue({
            code: "custom",
            path: ["actions", i, "agentProfileId"],
            message: "Escolha o agente",
          });
        }
        if (!a.objective?.trim()) {
          ctx.addIssue({
            code: "custom",
            path: ["actions", i, "objective"],
            message: "Escreva o objetivo",
          });
        }
        if (!AI_EMAIL_TRIGGERS.includes(v.trigger)) {
          ctx.addIssue({
            code: "custom",
            path: ["actions", i, "actionType"],
            message: "E-mail da IA só vale para negócio parado, criado ou que mudou de etapa",
          });
        }
      }
    });
  });

export type WorkflowFormValues = z.infer<typeof workflowFormSchema>;

export function workflowFormToPayload(
  values: WorkflowFormValues,
): CreateWorkflowRequest | UpdateWorkflowRequest {
  const conditions: WorkflowConditionInput[] = values.conditions
    .filter((c) => c.field && c.value)
    .map((c, i) => ({
      id: null,
      field: c.field,
      operator: c.operator as ConditionOperator,
      value: c.value,
      sortOrder: i,
    }));

  const actions = values.actions.map((a, i) => {
    const config: Record<string, unknown> = {};
    if (a.actionType === "CREATE_TASK") {
      if (a.title) config.title = a.title;
      if (a.description) config.description = a.description;
      if (a.priority) config.priority = a.priority;
      if (a.userId) config.assigneeId = a.userId;
      const due = Number(a.dueInDays);
      if (a.dueInDays && !Number.isNaN(due) && due > 0) config.dueInDays = due;
    } else if (a.actionType === "SEND_NOTIFICATION") {
      if (a.userId) config.userId = a.userId;
      if (a.title) config.title = a.title;
      if (a.message) config.body = a.message;
    } else if (a.actionType === "SEND_WHATSAPP_MESSAGE") {
      config.message = a.message ?? "";
    } else if (a.actionType === "SEND_AI_EMAIL") {
      config.agentProfileId = a.agentProfileId;
      config.objective = a.objective?.trim();
      config.maxSends = Math.min(5, Math.max(1, Number(a.maxSends) || 2));
      config.everyHours = Math.min(336, Math.max(24, Number(a.everyHours) || 72));
      // Sem isto, toda edição pediria uma nova amostra (o backend recria as ações).
      if (a.previewedAt) config.previewedAt = a.previewedAt;
    } else if (a.actionType === "EXECUTE_CAMPAIGN") {
      if (a.campaignId) config.campaignId = a.campaignId;
    } else {
      if (a.title) config.subject = a.title;
      if (a.description) config.description = a.description;
      if (a.activityType) config.type = a.activityType;
    }
    return {
      id: null,
      actionType: a.actionType as WorkflowActionType,
      sortOrder: i,
      config,
    };
  });

  const payload: CreateWorkflowRequest = {
    name: values.name,
    trigger: values.trigger,
    conditions,
    actions,
  };
  if (values.description) payload.description = values.description;
  if (values.trigger === "OPPORTUNITY_STALLED" && values.stalledAfterHours) {
    payload.stalledAfterHours = Number(values.stalledAfterHours);
  }
  return payload;
}

function parseConfig(config: string): Record<string, unknown> {
  if (!config) return {};
  try {
    return JSON.parse(config) as Record<string, unknown>;
  } catch {
    return {};
  }
}

export function workflowToFormValues(workflow: Workflow): WorkflowFormValues {
  return {
    name: workflow.name,
    description: workflow.description ?? "",
    trigger: workflow.trigger,
    stalledAfterHours: workflow.stalledAfterHours ? String(workflow.stalledAfterHours) : "",
    conditions: workflow.conditions.map((c) => ({
      field: c.field,
      operator: c.operator,
      value: c.value,
    })),
    actions: workflow.actions.map((a) => {
      const cfg = parseConfig(a.config);
      return {
        actionType: a.actionType,
        title: (cfg.title ?? cfg.subject ?? "") as string,
        description: (cfg.description ?? "") as string,
        priority: (cfg.priority as (typeof TASK_PRIORITIES)[number] | undefined) ?? undefined,
        dueInDays: cfg.dueInDays != null ? String(cfg.dueInDays) : "",
        activityType: (cfg.type as (typeof ACTIVITY_TYPES)[number] | undefined) ?? "OTHER",
        userId: ((cfg.userId ?? cfg.assigneeId ?? "") as string) || undefined,
        message: (cfg.body ?? cfg.message ?? "") as string,
        campaignId: (cfg.campaignId ?? "") as string,
        agentProfileId: (cfg.agentProfileId ?? "") as string,
        objective: (cfg.objective ?? "") as string,
        maxSends: cfg.maxSends != null ? String(cfg.maxSends) : "2",
        everyHours: cfg.everyHours != null ? String(cfg.everyHours) : "72",
        previewedAt: (cfg.previewedAt ?? "") as string,
      };
    }),
  };
}

export function useWorkflowPermissions() {
  const { can } = useAuthorization();
  return {
    canCreate: can("workflow:create"),
    canUpdate: can("workflow:update"),
    canDelete: can("workflow:delete"),
    canRead: can("workflow:read"),
  };
}
