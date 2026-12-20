import type { InvitationStatus } from "@/features/identity/invitations/types/invitation.types";

/** POST /company-invitations (exclusivo SUPER_ADMIN). */
export type CreateCompanyInvitationRequest = {
  email: string;
  name?: string;
  segment: string;
  enabledModules: string[];
  plan: string;
  maxUsers: number;
  /** Default `true`. `false` = não envia e-mail; o link fica para cópia/WhatsApp. */
  sendEmail?: boolean;
  /** Dados da empresa adiantados pelo admin; o convidado confere ao aceitar. */
  company?: CompanyPrefill;
  /** WhatsApp do convidado: o link vai pelo WhatsApp conectado da empresa. */
  whatsappPhone?: string;
};

/** Dados adiantados no convite: todos opcionais (só os preenchidos são enviados). */
export type CompanyPrefill = Partial<InvitedCompanyDetails>;

/** Documento lido no modal de convite e os campos achados nele. */
export type DocumentReadResult = {
  documentType: "CNPJ_CARD" | "CNH" | "CPF_RECEIPT";
  company: CompanyPrefill;
};

export type CompanyInvitation = {
  id: string;
  email: string;
  inviteeName: string | null;
  segment: string;
  enabledModules: string[];
  plan: string;
  maxUsers: number;
  status: InvitationStatus;
  companyId: string | null;
  invitedBy: string | null;
  expiresAt: string;
  createdAt: string;
  company: CompanyPrefill | null;
};

export type CompanyInvitationLink = {
  invitation: CompanyInvitation;
  url: string;
  /** `null` quando não foi pedido; `false` quando a empresa não tem WhatsApp conectado. */
  whatsAppSent?: boolean | null;
};

/** GET /company-invitations/preview (público). */
export type CompanyInvitationPreview = {
  email: string;
  inviteeName: string | null;
  segment: string;
  plan: string;
  maxUsers: number;
  status: InvitationStatus;
  expiresAt: string;
  hasAccount: boolean;
  company: CompanyPrefill | null;
  /** Módulos que quem convidou habilitou (só leitura). */
  enabledModules: string[];
  /** Centavos por módulo; `null` = sob consulta; ausente = sem valor cadastrado. */
  modulePrices: Record<string, number | null>;
  planMonthlyPriceCents: number | null;
  /** E-mail de quem enviou o convite: o contato de suporte do convidado. */
  supportEmail: string | null;
  /** Conta existente: já definiu a senha nova exigida neste convite. */
  passwordUpdated: boolean;
  documents: InvitationDocument[];
};

/** Documento adiantado pelo dono do CRM no convite. */
export type InvitationDocument = {
  id: string;
  fileName: string;
  contentType: string;
  sizeBytes: number;
  createdAt: string;
};

export type ModuleRequestResult = { sent: boolean; supportEmail: string | null };

/** Dados da empresa preenchidos pelo convidado. */
export type InvitedCompanyDetails = {
  legalName: string;
  tradingName: string;
  /** CNPJ ou CPF; opcional. */
  cnpj?: string;
  email: string;
  phone: string;
  addressZipCode: string;
  addressStreet: string;
  addressNumber: string;
  addressComplement?: string;
  addressNeighborhood: string;
  addressCity: string;
  addressState: string;
};
