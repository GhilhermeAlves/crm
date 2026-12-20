import { SEGMENT_OPTIONS } from "@/features/identity/modules/types/modules.types";
import type { CompanyInvitationPreview, InvitedCompanyDetails } from "../types";

export const SEGMENT_LABEL = new Map<string, string>(
  SEGMENT_OPTIONS.map((option) => [option.value, option.label]),
);

export const EMPTY_COMPANY: InvitedCompanyDetails = {
  legalName: "",
  tradingName: "",
  cnpj: "",
  email: "",
  phone: "",
  addressZipCode: "",
  addressStreet: "",
  addressNumber: "",
  addressComplement: "",
  addressNeighborhood: "",
  addressCity: "",
  addressState: "",
};

export type CompanyField = { key: keyof InvitedCompanyDetails; label: string; optional?: boolean };

/** Etapa "Cadastro": dados da empresa sem o endereço. */
export const REGISTRATION_FIELDS: CompanyField[] = [
  { key: "legalName", label: "Razão social" },
  { key: "tradingName", label: "Nome fantasia" },
  { key: "cnpj", label: "CNPJ ou CPF", optional: true },
  { key: "email", label: "E-mail da empresa" },
  { key: "phone", label: "Telefone" },
];

/** Etapa "Endereço". */
export const ADDRESS_FIELDS: CompanyField[] = [
  { key: "addressZipCode", label: "CEP" },
  { key: "addressStreet", label: "Rua" },
  { key: "addressNumber", label: "Número" },
  { key: "addressComplement", label: "Complemento", optional: true },
  { key: "addressNeighborhood", label: "Bairro" },
  { key: "addressCity", label: "Cidade" },
  { key: "addressState", label: "Estado (UF)" },
];

/** Dados que o admin adiantou no convite, com o e-mail do convite como padrão. */
export function initialCompany(preview: CompanyInvitationPreview): InvitedCompanyDetails {
  const prefill = Object.fromEntries(
    Object.entries(preview.company ?? {}).filter(([, v]) => typeof v === "string" && v.trim()),
  );
  return { ...EMPTY_COMPANY, email: preview.email, ...prefill };
}

export function missingField(
  company: InvitedCompanyDetails,
  fields: CompanyField[],
): string | null {
  const missing = fields.find((f) => !f.optional && !company[f.key]?.trim());
  return missing ? `Preencha: ${missing.label}.` : null;
}

export type HttpError = {
  response?: { status?: number; data?: { message?: unknown; invitationStatus?: unknown } };
};

export function errorMessage(error: unknown): string {
  const response = (error as HttpError)?.response;
  if (!response) return "Não foi possível falar com o servidor. Tente novamente.";
  const message = response.data?.message;
  if (typeof message === "string" && message.trim()) return message;
  return "Não foi possível concluir agora. Confira os dados e tente novamente.";
}

export function formatBytes(bytes: number): string {
  if (bytes < 1024 * 1024) return `${Math.max(1, Math.round(bytes / 1024))} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1).replace(".", ",")} MB`;
}
