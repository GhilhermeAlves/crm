import api from "@/lib/api";
import type {
  CompanyInvitation,
  CompanyInvitationLink,
  CompanyInvitationPreview,
  CreateCompanyInvitationRequest,
  DocumentReadResult,
  InvitedCompanyDetails,
} from "./types";

const BASE = "/company-invitations";

/** Convite de criação de empresa: administração (SUPER_ADMIN) e fluxo público. */
export const CompanyInvitationService = {
  async list(): Promise<CompanyInvitation[]> {
    const response = await api.get<CompanyInvitation[]>(BASE);
    return response.data;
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
  async accept(token: string, company: InvitedCompanyDetails): Promise<CompanyInvitation> {
    const response = await api.post<CompanyInvitation>(`${BASE}/accept`, { token, company });
    return response.data;
  },
};
