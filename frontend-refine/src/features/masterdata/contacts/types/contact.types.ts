export type Contact = {
  id: string;
  companyId: string;
  firstName: string;
  lastName: string;
  email: string | null;
  phone: string | null;
  mobile: string | null;
  notes: string | null;
  birthDate: string | null;
  cpf: string | null;
  rg: string | null;
  rgIssuer: string | null;
  gender: string | null;
  maritalStatus: string | null;
  professionalStatus: string | null;
  zipCode: string | null;
  street: string | null;
  addressNumber: string | null;
  addressComplement: string | null;
  neighborhood: string | null;
  city: string | null;
  state: string | null;
  healthPlan: string | null;
  healthPlanNumber: string | null;
  recordNumber: string | null;
  referralSource: string | null;
  hasGuardian: boolean;
  guardianName: string | null;
  guardianCpf: string | null;
  guardianPhone: string | null;
  createdAt: string;
  /** Módulo Pacientes (V104): contato marcado como paciente. */
  isPatient?: boolean;
  /** Quando o contato pediu para não receber e-mails; vazio = recebe. */
  emailOptOutAt?: string | null;
  patientSince?: string | null;
  photoStorageId?: string | null;
};

export type CreateContactRequest = {
  firstName: string;
  lastName?: string;
  email?: string;
  phone?: string;
  mobile?: string;
  notes?: string;
  birthDate?: string;
  cpf?: string;
  rg?: string;
  rgIssuer?: string;
  gender?: string;
  maritalStatus?: string;
  professionalStatus?: string;
  zipCode?: string;
  street?: string;
  addressNumber?: string;
  addressComplement?: string;
  neighborhood?: string;
  city?: string;
  state?: string;
  healthPlan?: string;
  healthPlanNumber?: string;
  recordNumber?: string;
  referralSource?: string;
  hasGuardian?: boolean;
  guardianName?: string;
  guardianCpf?: string;
  guardianPhone?: string;
};

export type UpdateContactRequest = {
  firstName?: string;
  lastName?: string;
  email?: string;
  phone?: string;
  mobile?: string;
  notes?: string;
  birthDate?: string;
  cpf?: string;
  rg?: string;
  rgIssuer?: string;
  gender?: string;
  maritalStatus?: string;
  professionalStatus?: string;
  zipCode?: string;
  street?: string;
  addressNumber?: string;
  addressComplement?: string;
  neighborhood?: string;
  city?: string;
  state?: string;
  healthPlan?: string;
  healthPlanNumber?: string;
  recordNumber?: string;
  referralSource?: string;
  hasGuardian?: boolean;
  guardianName?: string;
  guardianCpf?: string;
  guardianPhone?: string;
  /** true = volta a receber e-mails (limpa o descadastro). */
  emailOptIn?: boolean;
};

// ---------------------------------------------------------------------------
// Customer 360
// ---------------------------------------------------------------------------

export type ContactSummary = {
  id: string;
  fullName: string;
  email: string | null;
  phone: string | null;
  notes: string | null;
  initials: string;
  createdAt: string;
  lastInteractionAt: string;
  atRisk: boolean;
  riskMessage: string | null;
};

export type OpportunityItem = {
  id: string;
  title: string;
  value: number;
  stageName: string;
  probability: number;
  status: "OPEN" | "WON" | "LOST";
  statusLabel: string;
  pipelineName: string;
  assignedTo: string | null;
  expectedCloseDate: string | null;
};

export type TaskItem = {
  id: string;
  title: string;
  status: "PENDING" | "IN_PROGRESS" | "COMPLETED" | "CANCELLED";
  priority: "LOW" | "MEDIUM" | "HIGH" | null;
  dueAt: string | null;
  assigneeId: string | null;
  completedAt: string | null;
  overdue: boolean;
};

export type TimelineEvent = {
  id: string;
  type:
    | "ACTIVITY"
    | "TASK_CREATED"
    | "TASK_COMPLETED"
    | "OPPORTUNITY_CREATED"
    | "OPPORTUNITY_MOVED"
    | "OPPORTUNITY_WON"
    | "OPPORTUNITY_LOST";
  title: string;
  description: string | null;
  occurredAt: string;
  referenceId: string;
  subject: string;
};

export type NextAction = {
  type: "FOLLOW_UP" | "COMPLETE_TASK" | "REVIEW_CLOSING" | "FORMAL_PROPOSAL" | "NONE";
  title: string;
  description: string;
  priority: number;
};

export type Customer360 = {
  companyId: string;
  contact: ContactSummary;
  openOpportunities: number;
  openValue: number;
  opportunities: OpportunityItem[];
  tasks: TaskItem[];
  timeline: TimelineEvent[];
  nextAction: NextAction;
};

export const OPPORTUNITY_STATUS_LABELS: Record<string, string> = {
  OPEN: "Aberta",
  WON: "Ganha",
  LOST: "Perdida",
};

export const TASK_STATUS_LABELS: Record<string, string> = {
  PENDING: "Pendente",
  IN_PROGRESS: "Em andamento",
  COMPLETED: "Concluída",
  CANCELLED: "Cancelada",
};

export const TASK_PRIORITY_LABELS: Record<string, string> = {
  LOW: "Baixa",
  MEDIUM: "Média",
  HIGH: "Alta",
};

// ---------------------------------------------------------------------------
// Ficha de relacionamento
// ---------------------------------------------------------------------------

/** Autorização para receber mensagens enviadas por iniciativa da empresa. */
export type MessagingConsent = "UNKNOWN" | "GRANTED" | "DENIED";

export type ContactTag = { id: string; name: string; color: string };

export type ContactProfileRequest = {
  consent: MessagingConsent;
  defaultQueueId: string | null;
  defaultAssigneeId: string | null;
  preferredPhone: string | null;
  /** Onde o cliente trabalha (texto livre). */
  companyName: string | null;
  jobTitle: string | null;
};

export type ContactProfile = ContactProfileRequest & {
  defaultQueueName: string | null;
  defaultAssigneeName: string | null;
  /** Números conhecidos: do cadastro e das conversas. */
  phones: string[];
  tags: ContactTag[];
  consentHistory: { consent: MessagingConsent; actorName: string | null; createdAt: string }[];
  /** Conversa mais recente. */
  conversationId: string | null;
  tickets: number;
  closedTickets: number;
  wonValue: number;
};
