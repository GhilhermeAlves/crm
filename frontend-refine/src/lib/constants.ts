export const API_VERSION = "v1";

export const ROUTES = {
  HOME: "/",
  LOGIN: "/login",
  REGISTER: "/register",
  FORGOT_PASSWORD: "/forgot-password",
  RESET_PASSWORD: "/reset-password",
  DASHBOARD: "/crm",
  CRM: "/crm",
  ONBOARDING: "/onboarding",
  TENANTS: "/tenants",
  TENANTS_NEW: "/tenants/new",
  COMPANY_MODULES: "/tenants/modules",
  USERS: "/users",
  USERS_NEW: "/users/new",
  MEMBERS: "/members",
  INVITATIONS: "/invitations",
  PROFILE: "/profile",
  ROLES: "/settings/roles",
  ROLES_NEW: "/settings/roles/new",
  PERMISSIONS: "/settings/permissions",
  LEADS: "/leads",
  LEADS_NEW: "/leads/new",
  CONTACTS: "/contacts",
  PATIENTS: "/patients",
  PEOPLE: "/people",
  PEOPLE_CUSTOMERS: "/people/customers",
  PEOPLE_SUPPLIERS: "/people/suppliers",
  PEOPLE_EMPLOYEES: "/people/employees",
  PEOPLE_LOCATIONS: "/people/locations",
  SETTINGS_PERSON_FIELDS: "/settings/person-fields",
  PIPELINE: "/pipeline",
  PRODUCTS: "/produtos",
  SALES_CENTER: "/central-vendas",
  ORDERS: "/pedidos",
  CAMPAIGNS: "/campaigns",
  CAMPAIGNS_NEW: "/campaigns/new",
  PUBLICATIONS: "/publications",
  PUBLICATIONS_NEW: "/publications/new",
  REPORTS: "/reports",
  PAYMENT_PENDING: "/pagamento-pendente",
  SETTINGS: "/settings",
  SETTINGS_BILLING: "/settings/billing",
  SETTINGS_USERS: "/settings/users",
  SETTINGS_ROLES: "/settings/roles",
  SETTINGS_AGENDA: "/settings/agenda",
  SETTINGS_AGENT_CONFIG: "/settings/agent-config",
  SETTINGS_AGENTS: "/settings/agents",
  APPS: "/connections/apps",
  SETTINGS_WHATSAPP: "/connections/integrations/whatsapp",
  SETTINGS_EMAIL: "/connections/integrations/email",
  SETTINGS_IMPORT: "/settings/import",
  SETTINGS_TELEGRAM: "/connections/integrations/telegram",
  SETTINGS_COMPANY: "/settings/company",
  SETTINGS_COMPANY_PREFERENCES: "/settings/company/preferences",
  SETTINGS_COMPANY_USERS_NEW: "/settings/company/users/new",
  SETTINGS_COMPANY_USERS: "/settings/company/users",
  AUDIT: "/audit",
  AGENDA: "/agenda",
  TASKS: "/tasks",
  CATALOG: "/catalog",
  INVENTORY: "/estoque",
  ACTIVITIES: "/activities",
  WORKFLOWS: "/workflows",
  INBOX: "/inbox",
  LIVE: "/live",
  TEAM_CHAT: "/team-chat",
  CHANNELS: "/connections/channels",
  CONNECTIONS_INTEGRATIONS: "/connections/integrations",
  INTEGRATIONS_INBOUND: "/connections/integrations/receber-dados",
  INTEGRATIONS_ADDRESSES: "/connections/integrations/enderecos",
  INTEGRATIONS_HTTP: "/connections/integrations/conexoes",
  INTEGRATIONS_WEBHOOKS: "/connections/integrations/api-webhook",
  INTEGRATIONS_API_KEYS: "/connections/integrations/chaves-de-api",
  INTEGRATIONS_MCP: "/connections/integrations/mcp",
  SETTINGS_ATTENDANCE: "/settings/atendimento",
  FOLLOW_UP_SEQUENCES: "/follow-up-sequences",
  STORAGE: "/storage",
  NOTIFICATIONS: "/notifications",
  ASSISTANT: "/assistant",
  DESIGN_SYSTEM: "/design-system",
  SETTINGS_DOCUMENTS: "/settings/documents",
  SETTINGS_TRICHOLOGY: "/settings/trichology",
  SETTINGS_DOCUMENTS_ANAMNESIS: "/settings/documents/anamnesis",
  SETTINGS_DOCUMENTS_PRESCRIPTIONS: "/settings/documents/prescriptions",
  FINANCE: "/finance",
  FINANCE_CONTROL: "/finance/control",
  FINANCE_CREDIT_SIMULATOR: "/finance/credit-simulator",
  FINANCE_CARD_FEES: "/finance/card-fees",
  CARD_FEE_PRESETS: "/card-fee-presets",
  REPORTS_ANALYTICS: "/reports/analytics",
  REPORTS_OVERVIEW: "/reports/overview",
  REPORTS_AGENDA: "/reports/agenda",
  REPORTS_CASH_FLOW: "/reports/cash-flow",
  REPORTS_REVENUE: "/reports/revenue",
  REPORTS_EXPORT: "/reports/export",
} as const;

export const PUBLIC_ROUTES = [
  ROUTES.LOGIN,
  ROUTES.REGISTER,
  ROUTES.FORGOT_PASSWORD,
  ROUTES.RESET_PASSWORD,
] as const;

export const AUTH_ROUTES = [
  ROUTES.LOGIN,
  ROUTES.REGISTER,
  ROUTES.FORGOT_PASSWORD,
  ROUTES.RESET_PASSWORD,
] as const;

/** Página oficial do convite. O token vai só no caminho da URL (nunca em storage). */
export function invitationPath(token: string): string {
  return `/convite/${encodeURIComponent(token)}`;
}

/** Página do convite de criação de empresa (público). */
export function companyInvitationPath(token: string): string {
  return `/convite-empresa/${encodeURIComponent(token)}`;
}

export function campaignEditPath(id: string): string {
  return `${ROUTES.CAMPAIGNS}/${id}/edit`;
}

export function publicationEditPath(id: string): string {
  return `${ROUTES.PUBLICATIONS}/${id}/edit`;
}
