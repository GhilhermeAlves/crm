import api from "@/lib/api";
import type {
  CompanyInvitation,
  CompanyInvitationLink,
  CompanyInvitationPreview,
  CreateCompanyInvitationRequest,
  DocumentReadResult,
  InvitationDocument,
  ModuleRequestResult,
  InvitedCompanyDetails,
} from "./types";

const BASE = "/company-invitations";

/** Convite de criação de empresa: administração (SUPER_ADMIN) e fluxo público. */
export const CompanyInvitationService = {
  async list(): Promise<CompanyInvitation[]> {
    const response = await api.get<CompanyInvitation[]>(BASE);
    return response.data;
  },
  /** Se a empresa de quem convida tem WhatsApp conectado para mandar o link. */
  async whatsAppAvailable(): Promise<boolean> {
    const response = await api.get<{ available: boolean }>(`${BASE}/whatsapp-available`);
    return response.data.available;
  },
  async create(data: CreateCompanyInvitationRequest): Promise<CompanyInvitationLink> {
    const response = await api.post<CompanyInvitationLink>(BASE, data);
    return response.data;
  },
  async revoke(id: string): Promise<void> {
    await api.delete(`${BASE}/${id}`);
  },
  /** Exclui de vez um convite já revogado (some da lista). */
  async remove(id: string): Promise<void> {
    await api.delete(`${BASE}/${id}/permanent`);
  },
  /** Novo link: o anterior deixa de valer. `send=true` reenvia por e-mail com o link novo. */
  async regenerate(id: string, send = false): Promise<CompanyInvitationLink> {
    const response = await api.post<CompanyInvitationLink>(`${BASE}/${id}/regenerate`, null, {
      params: { send },
    });
    return response.data;
  },
  /** Lê o cartão CNPJ, a CNH ou o comprovante de CPF (PDF com texto); nada é gravado. */
  async readDocument(file: File): Promise<DocumentReadResult> {
    const form = new FormData();
    form.append("file", file);
    const response = await api.post<DocumentReadResult>(`${BASE}/read-document`, form, {
      headers: { "Content-Type": null },
    });
    return response.data;
  },
  async preview(token: string): Promise<CompanyInvitationPreview> {
    const response = await api.get<CompanyInvitationPreview>(`${BASE}/preview`, {
      params: { token },
    });
    return response.data;
  },
  async register(data: {
    token: string;
    name: string;
    password: string;
    company: InvitedCompanyDetails;
  }): Promise<CompanyInvitation> {
    const response = await api.post<CompanyInvitation>(`${BASE}/register`, data);
    return response.data;
  },
  /** Documentos adiantados no convite (PDF, JPG ou PNG até 10 MB). */
  async uploadDocument(invitationId: string, file: File): Promise<InvitationDocument> {
    const form = new FormData();
    form.append("file", file);
    const response = await api.post<InvitationDocument>(`${BASE}/${invitationId}/documents`, form, {
      headers: { "Content-Type": null },
    });
    return response.data;
  },
  /** Público: baixa um documento do convite. O token vai no corpo, nunca na URL. */
  async downloadDocument(token: string, documentId: string): Promise<Blob> {
    const response = await api.post<Blob>(
      `${BASE}/documents/${documentId}/download`,
      { token },
      { responseType: "blob" },
    );
    return response.data;
  },
  /** Público: pede um módulo não assinado. Nada é ativado: vai e-mail para quem convidou. */
  async requestModule(token: string, module: string): Promise<ModuleRequestResult> {
    const response = await api.post<ModuleRequestResult>(`${BASE}/module-request`, {
      token,
      module,
    });
    return response.data;
  },
  /** Conta que já existia: senha nova obrigatória antes de concluir o convite. */
  async updatePassword(token: string, newPassword: string): Promise<void> {
    await api.post(`${BASE}/password`, { token, newPassword });
  },
  async accept(token: string, company: InvitedCompanyDetails): Promise<CompanyInvitation> {
    const response = await api.post<CompanyInvitation>(`${BASE}/accept`, { token, company });
    return response.data;
  },
};
