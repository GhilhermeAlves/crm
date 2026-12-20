export type CompanyModuleName =
  | "CRM"
  | "SALES"
  | "PATIENTS"
  | "AGENDA"
  | "FINANCE"
  | "TASKS"
  | "ASSISTANT"
  | "INBOX"
  | "CHANNELS"
  | "FOLLOW_UPS"
  | "CAMPAIGNS"
  | "WORKFLOWS"
  | "CATALOG"
  | "INVENTORY"
  | "REPORTS"
  | "STORAGE"
  | "AGENDA_SETTINGS"
  | "EMAIL_SETTINGS"
  | "AI_AGENT"
  | "DOCUMENTS"
  | "DATA_MIGRATION"
  | "ROLES"
  | "AUDIT"
  | "CREDIT_SIMULATOR"
  | "CARD_FEES"
  | "PATIENT_BILLING"
  | "WHATSAPP"
  | "TELEGRAM"
  | "PEOPLE"
  | "SUPPLIERS"
  | "EMPLOYEES"
  | "LOCATIONS"
  | "TRICHOLOGY";

export type CompanySegment = "GENERIC" | "DENTAL" | "OCCUPATIONAL_SAFETY" | "TRICHOLOGY";

/** Só Odontologia e Tricologia têm pacientes (espelha CompanySegment.hasPatients no backend). */
export function segmentHasPatients(segment: CompanySegment | string | null | undefined): boolean {
  return segment === "DENTAL" || segment === "TRICHOLOGY";
}

export type CompanyModules = {
  companyId: string;
  segment: CompanySegment;
  enabledModules: CompanyModuleName[];
  /** Especialidade fixa desde o cadastro (V217); só a empresa da plataforma vem `false`. */
  segmentLocked: boolean;
};

export type UpdateCompanyModulesRequest = {
  segment: CompanySegment;
  enabledModules: CompanyModuleName[];
};

export const MODULE_OPTIONS: { value: CompanyModuleName; label: string; description: string }[] = [
  { value: "CRM", label: "Comercial", description: "Leads e histórico de interações" },
  { value: "SALES", label: "Vendas", description: "Pipeline, central de vendas e pedidos" },
  {
    value: "PATIENTS",
    label: "Pacientes",
    description: "Lista e ficha de pacientes (área da saúde)",
  },
  { value: "AGENDA", label: "Agenda", description: "Agenda, cadeiras, bloqueios e retornos" },
  {
    value: "FINANCE",
    label: "Financeiro",
    description: "Lançamentos, contas a receber/pagar, simulador de crédito e taxas do cartão",
  },
  { value: "TASKS", label: "Tarefas", description: "Tarefas e atividades" },
  {
    value: "ASSISTANT",
    label: "Léo",
    description: "Assistente de IA da conta: conversa, sinais do dia e relatório",
  },
  {
    value: "INBOX",
    label: "Conversas",
    description: "Conversas, chat interno e painel ao vivo",
  },
  {
    value: "CHANNELS",
    label: "Canais",
    description: "Canais do atendimento, WhatsApp por QR code e Telegram do Léo",
  },
  { value: "FOLLOW_UPS", label: "Follow-ups", description: "Sequências de follow-up" },
  { value: "CAMPAIGNS", label: "Campanhas", description: "Campanhas de mensagens" },
  { value: "WORKFLOWS", label: "Automações", description: "Workflows e automações" },
  { value: "CATALOG", label: "Catálogo", description: "Catálogo de serviços e produtos" },
  { value: "INVENTORY", label: "Estoque", description: "Controle de estoque" },
  { value: "REPORTS", label: "Relatórios", description: "Relatórios e exportações" },
  { value: "STORAGE", label: "Arquivos", description: "Arquivos e modelos" },
  {
    value: "AGENDA_SETTINGS",
    label: "Configurações da agenda",
    description: "Ajustes, disponibilidade, cadeiras, feriados e notificações",
  },
  {
    value: "AI_AGENT",
    label: "Agente de IA",
    description: "Configuração do agente de atendimento",
  },
  {
    value: "DOCUMENTS",
    label: "Documentos",
    description: "Modelos de documentos, anamnese e receituários",
  },
  {
    value: "DATA_MIGRATION",
    label: "Migração de dados",
    description: "Importar pacientes e procedimentos de outro sistema",
  },
  { value: "ROLES", label: "Perfis e Permissões", description: "Perfis de acesso da equipe" },
  { value: "AUDIT", label: "Auditoria", description: "Histórico de ações no sistema" },
  {
    value: "CREDIT_SIMULATOR",
    label: "Simulador e taxas do cartão",
    description: "Simulação de parcelamento e taxas da maquininha de 1x a 12x",
  },
  {
    value: "PATIENT_BILLING",
    label: "Cobrança de pacientes",
    description: "Boleto e Pix pelo Asaas a partir de lançamentos e orçamentos",
  },
  { value: "WHATSAPP", label: "WhatsApp", description: "Conexão do WhatsApp por QR code" },
  {
    value: "TELEGRAM",
    label: "Telegram (Léo)",
    description: "Assistente Léo pelo Telegram (em Integrações)",
  },
  {
    value: "PEOPLE",
    label: "Pessoas e Clientes",
    description: "Cadastro geral de pessoas e lista de clientes",
  },
  {
    value: "SUPPLIERS",
    label: "Fornecedores",
    description: "Laboratórios, dentais e prestadores (contas a pagar e estoque)",
  },
  {
    value: "EMPLOYEES",
    label: "Funcionários",
    description: "Funcionários, cargos e profissionais com especialidade e conselho",
  },
  {
    value: "LOCATIONS",
    label: "Localidades",
    description: "Países, estados, cidades e bairros usados nos endereços e no CEP",
  },
];

/**
 * Especialidade: a mesma lista nomeia a especialidade da empresa (Empresas,
 * Módulos) e a do profissional convidado (Convites, Usuários).
 */
export const SEGMENT_OPTIONS: { value: CompanySegment; label: string }[] = [
  { value: "GENERIC", label: "Geral" },
  { value: "DENTAL", label: "Odontologia" },
  { value: "OCCUPATIONAL_SAFETY", label: "Tec. Segurança do Trabalho" },
  { value: "TRICHOLOGY", label: "Tricologia" },
];

export const SEGMENT_DEFAULT_MODULES: Record<CompanySegment, CompanyModuleName[]> = {
  GENERIC: [
    "PEOPLE",
    "SUPPLIERS",
    "EMPLOYEES",
    "LOCATIONS",
    "CRM",
    "SALES",
    "AGENDA",
    "FINANCE",
    "CREDIT_SIMULATOR",
    "PATIENT_BILLING",
    "TASKS",
    "ASSISTANT",
    "INBOX",
    "CHANNELS",
    "WHATSAPP",
    "FOLLOW_UPS",
    "CAMPAIGNS",
    "WORKFLOWS",
    "CATALOG",
    "INVENTORY",
    "REPORTS",
    "STORAGE",
    "AGENDA_SETTINGS",
    "AI_AGENT",
    "TELEGRAM",
    "DOCUMENTS",
    "DATA_MIGRATION",
    "ROLES",
    "AUDIT",
  ],
  DENTAL: [
    "PEOPLE",
    "SUPPLIERS",
    "EMPLOYEES",
    "LOCATIONS",
    "PATIENTS",
    "AGENDA",
    "FINANCE",
    "CREDIT_SIMULATOR",
    "PATIENT_BILLING",
    "TASKS",
    "ASSISTANT",
    "INBOX",
    "CHANNELS",
    "WHATSAPP",
    "CATALOG",
    "REPORTS",
    "STORAGE",
    "AGENDA_SETTINGS",
    "AI_AGENT",
    "TELEGRAM",
    "DOCUMENTS",
    "DATA_MIGRATION",
    "ROLES",
    "AUDIT",
  ],
  TRICHOLOGY: [
    "TRICHOLOGY",
    "PEOPLE",
    "SUPPLIERS",
    "EMPLOYEES",
    "LOCATIONS",
    "PATIENTS",
    "AGENDA",
    "FINANCE",
    "CREDIT_SIMULATOR",
    "PATIENT_BILLING",
    "TASKS",
    "ASSISTANT",
    "INBOX",
    "CHANNELS",
    "WHATSAPP",
    "CATALOG",
    "REPORTS",
    "STORAGE",
    "AGENDA_SETTINGS",
    "AI_AGENT",
    "TELEGRAM",
    "DOCUMENTS",
    "DATA_MIGRATION",
    "ROLES",
    "AUDIT",
  ],
  OCCUPATIONAL_SAFETY: [
    "PEOPLE",
    "SUPPLIERS",
    "EMPLOYEES",
    "LOCATIONS",
    "AGENDA",
    "FINANCE",
    "CREDIT_SIMULATOR",
    "PATIENT_BILLING",
    "TASKS",
    "CATALOG",
    "REPORTS",
    "STORAGE",
    "AGENDA_SETTINGS",
    "DOCUMENTS",
    "DATA_MIGRATION",
    "ROLES",
    "AUDIT",
  ],
};

/**
 * Módulos ao trocar a especialidade: valem os que a empresa já tinha. Só Pacientes liga
 * sozinho quando a anterior não tinha esse módulo (Tricologia é decidida no backend).
 */
export function modulesForSegment(
  modules: CompanyModuleName[],
  from: CompanySegment,
  to: CompanySegment,
): CompanyModuleName[] {
  const needsPatients =
    segmentHasPatients(to) && !segmentHasPatients(from) && !modules.includes("PATIENTS");
  return needsPatients ? [...modules, "PATIENTS"] : modules;
}

/** Todos os módulos, na ordem do enum do backend. */
export const ALL_COMPANY_MODULES: CompanyModuleName[] = MODULE_OPTIONS.map(
  (option) => option.value,
);

/** Módulos agrupados como no menu lateral (navigation.ts). */
export const MODULE_GROUPS: { title: string; modules: CompanyModuleName[] }[] = [
  // No menu, Pessoas fica dentro de Principal.
  {
    title: "Principal",
    modules: ["AGENDA", "TASKS", "PATIENTS", "PEOPLE", "SUPPLIERS", "EMPLOYEES", "LOCATIONS"],
  },
  { title: "Comercial", modules: ["CRM"] },
  { title: "Vendas", modules: ["SALES"] },
  { title: "Atendimento", modules: ["INBOX", "ASSISTANT"] },
  { title: "Campanhas", modules: ["FOLLOW_UPS", "CAMPAIGNS", "WORKFLOWS"] },
  { title: "Conexões", modules: ["CHANNELS"] },
  {
    title: "Gestão",
    modules: ["FINANCE", "PATIENT_BILLING", "CATALOG", "INVENTORY", "STORAGE", "AUDIT", "REPORTS"],
  },
  {
    title: "Configurações",
    modules: ["AGENDA_SETTINGS", "AI_AGENT", "DOCUMENTS", "DATA_MIGRATION"],
  },
  { title: "Sistema", modules: ["ROLES"] },
];

/**
 * Módulos que vêm junto com outro e não têm checkbox próprio: ligar ou desligar o módulo
 * principal liga ou desliga também estes (WhatsApp e Telegram ficam dentro de Canais; o
 * simulador e as taxas do cartão, dentro do Financeiro).
 */
export const MODULE_BUNDLES: Partial<Record<CompanyModuleName, CompanyModuleName[]>> = {
  CHANNELS: ["WHATSAPP", "TELEGRAM"],
  FINANCE: ["CREDIT_SIMULATOR"],
};

/** O módulo e os que vêm junto com ele. */
export function withBundled(module: CompanyModuleName): CompanyModuleName[] {
  return [module, ...(MODULE_BUNDLES[module] ?? [])];
}

/**
 * Grupos e nomes dos módulos para a especialidade. Pacientes só existe em Odontologia e
 * Tricologia; nelas "Pessoas" é só o cadastro geral, pois os clientes são os pacientes.
 * Tricologia é especialidade e não aparece aqui: liga sozinha (CompanyModules no backend).
 */
export function moduleGroupsFor(segment: CompanySegment | string | null | undefined) {
  const health = segmentHasPatients(segment);
  return MODULE_GROUPS.map((group) => ({
    title: group.title,
    options: group.modules
      .filter((module) => module !== "PATIENTS" || health)
      .map((module) =>
        module === "PEOPLE" && health
          ? {
              value: module,
              label: "Pessoas",
              description: "Cadastro geral de pessoas. Desligar não afeta Pacientes",
            }
          : MODULE_OPTIONS.find((option) => option.value === module)!,
      ),
  }));
}

/**
 * Módulo de cada recurso de permissão (coluna permissions.resource). Recursos fora
 * do mapa (contatos, pessoas, empresa, perfis...) não dependem de módulo e aparecem sempre.
 */
export const PERMISSION_RESOURCE_MODULES: Record<string, CompanyModuleName> = {
  lead: "CRM",
  opportunity: "SALES",
  pipeline: "SALES",
  activity: "CRM",
  patient: "PATIENTS",
  appointment: "AGENDA",
  finance: "FINANCE",
  task: "TASKS",
  assistant: "ASSISTANT",
  suggestion: "ASSISTANT",
  "agent-config": "ASSISTANT",
  conversation: "INBOX",
  omnichannel: "INBOX",
  "team-chat": "INBOX",
  template: "INBOX",
  followup: "FOLLOW_UPS",
  "followup-sequence": "FOLLOW_UPS",
  campaign: "CAMPAIGNS",
  workflow: "WORKFLOWS",
  catalog: "CATALOG",
  inventory: "INVENTORY",
  supplier: "SUPPLIERS",
  employee: "EMPLOYEES",
  location: "LOCATIONS",
  report: "REPORTS",
  analytics: "REPORTS",
};
