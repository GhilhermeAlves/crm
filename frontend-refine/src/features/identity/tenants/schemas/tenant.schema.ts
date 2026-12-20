import { z } from "zod";
import { isValidCpfCnpj } from "@/lib/masks";
import type { CompanyModuleName } from "@/features/identity/modules/types/modules.types";

const phoneRegex = /^\(\d{2}\)\s?\d{4,5}-\d{4}$/;
const cepRegex = /^\d{5}-\d{3}$/;

export const tenantAddressSchema = z.object({
  zipCode: z.string().min(1, "CEP é obrigatório").regex(cepRegex, "CEP inválido (ex: 01001-000)"),
  street: z.string().min(1, "Logradouro é obrigatório").max(200),
  number: z.string().min(1, "Número é obrigatório").max(20),
  complement: z.string().max(100).optional().default(""),
  neighborhood: z.string().min(1, "Bairro é obrigatório").max(100),
  city: z.string().min(1, "Cidade é obrigatória").max(100),
  state: z.string().min(2, "Estado é obrigatório").max(2),
  country: z.string().min(1, "País é obrigatório").max(60).default("Brasil"),
});

export const tenantSchema = z.object({
  legalName: z
    .string()
    .min(1, "Razão Social é obrigatória")
    .max(200, "Razão Social deve ter no máximo 200 caracteres"),
  tradingName: z
    .string()
    .min(1, "Nome Fantasia é obrigatório")
    .max(200, "Nome Fantasia deve ter no máximo 200 caracteres"),
  // CNPJ ou CPF; opcional (empresa pode operar com CPF). Se informado, precisa ser válido.
  cnpj: z
    .string()
    .optional()
    .default("")
    .refine((val) => !val || isValidCpfCnpj(val), "CNPJ ou CPF inválido"),
  stateRegistration: z.string().max(30).optional().default(""),
  municipalRegistration: z.string().max(30).optional().default(""),
  email: z.string().min(1, "E-mail é obrigatório").email("E-mail inválido"),
  phone: z
    .string()
    .min(1, "Telefone é obrigatório")
    .regex(phoneRegex, "Telefone inválido (ex: (11) 99999-9999)"),
  website: z
    .string()
    .optional()
    .default("")
    .refine((val) => !val || /^https?:\/\/.+/.test(val), {
      message: "Website deve começar com http:// ou https://",
    }),
  status: z.enum(["active", "suspended", "onboarding", "inactive"]),
  plan: z.enum(["essential", "starter", "professional", "business", "enterprise"]),
  maxUsers: z
    .number({ invalid_type_error: "Limite de usuários é obrigatório" })
    .min(1, "Mínimo 1 usuário")
    .max(10000, "Máximo 10.000 usuários"),
  maxStorageMb: z
    .number({ invalid_type_error: "Limite de armazenamento é obrigatório" })
    .min(100, "Mínimo 100 MB")
    .max(1000000, "Máximo 1 TB"),
  maxContacts: z
    .number({ invalid_type_error: "Limite de contatos é obrigatório" })
    .min(1, "Mínimo 1 contato")
    .max(1000000, "Máximo 1.000.000 contatos"),
  logoUrl: z.string().nullable().optional().default(null),
  notes: z.string().max(2000).optional().default(""),
  address: tenantAddressSchema,
  segment: z.enum(["GENERIC", "DENTAL", "OCCUPATIONAL_SAFETY", "TRICHOLOGY"]),
  enabledModules: z.array(z.string()),
});

export type TenantFormData = z.infer<typeof tenantSchema>;
export type TenantAddressFormData = z.infer<typeof tenantAddressSchema>;

export const tenantStatusLabels: Record<string, string> = {
  active: "Ativa",
  suspended: "Suspensa",
  onboarding: "Em implantação",
  inactive: "Inativa",
};

export const tenantPlanLabels: Record<string, string> = {
  essential: "Essencial",
  starter: "Starter",
  professional: "Professional",
  business: "Business",
  enterprise: "Enterprise",
};

export type TenantPlanName = TenantFormData["plan"];

/** Limites padrão e preço de cada plano; os limites seguem CompanyPlan no backend. */
export const tenantPlanDefaults: Record<
  TenantPlanName,
  { maxUsers: number; maxStorageMb: number; maxContacts: number; price: string }
> = {
  essential: { maxUsers: 1, maxStorageMb: 1024, maxContacts: 500, price: "R$ 129/mês" },
  starter: { maxUsers: 2, maxStorageMb: 5120, maxContacts: 2000, price: "R$ 197/mês" },
  professional: { maxUsers: 5, maxStorageMb: 25600, maxContacts: 10000, price: "R$ 397/mês" },
  business: { maxUsers: 15, maxStorageMb: 51200, maxContacts: 50000, price: "R$ 797/mês" },
  enterprise: {
    maxUsers: 50,
    maxStorageMb: 512000,
    maxContacts: 200000,
    price: "a partir de R$ 1.500/mês",
  },
};

const ESSENTIAL_MODULES: CompanyModuleName[] = [
  "PATIENTS",
  "AGENDA",
  "AGENDA_SETTINGS",
  "CATALOG",
  "DOCUMENTS",
  "TASKS",
  "STORAGE",
  "PEOPLE",
  "SUPPLIERS",
  "EMPLOYEES",
  "LOCATIONS",
  "PATIENT_BILLING",
];
const STARTER_MODULES: CompanyModuleName[] = [
  ...ESSENTIAL_MODULES,
  "FINANCE",
  "CRM",
  "SALES",
  "REPORTS",
  "INVENTORY",
  "DATA_MIGRATION",
  "CREDIT_SIMULATOR",
];
const PROFESSIONAL_MODULES: CompanyModuleName[] = [
  ...STARTER_MODULES,
  "INBOX",
  "CHANNELS",
  "FOLLOW_UPS",
  "CAMPAIGNS",
  "ROLES",
  "AUDIT",
  // WhatsApp e Telegram vêm dentro de Canais (V214).
  "WHATSAPP",
  "TELEGRAM",
];
const BUSINESS_MODULES: CompanyModuleName[] = [
  ...PROFESSIONAL_MODULES,
  "WORKFLOWS",
  "ASSISTANT",
  "AI_AGENT",
];

/** Módulos que cada plano libera — espelho de CompanyPlan.defaultModules() no backend. */
export const tenantPlanModules: Record<TenantPlanName, CompanyModuleName[]> = {
  essential: ESSENTIAL_MODULES,
  starter: STARTER_MODULES,
  professional: PROFESSIONAL_MODULES,
  business: BUSINESS_MODULES,
  enterprise: [...BUSINESS_MODULES],
};

const PLAN_ORDER: TenantPlanName[] = ["essential", "starter", "professional", "business"];

/**
 * Menor plano que cobre os módulos marcados. Módulos fora de todos os planos (ex.: Tricologia,
 * Taxas do cartão) não sobem o plano: ficam como extras do convite.
 */
export function planCoveringModules(modules: readonly CompanyModuleName[]): TenantPlanName {
  const inSomePlan = new Set<CompanyModuleName>(BUSINESS_MODULES);
  const relevant = modules.filter((m) => inSomePlan.has(m));
  return (
    PLAN_ORDER.find((plan) => relevant.every((m) => tenantPlanModules[plan].includes(m))) ??
    "business"
  );
}
