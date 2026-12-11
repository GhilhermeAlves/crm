import api from "@/lib/api";
import type {
  Contact,
  ContactProfile,
  ContactProfileRequest,
  ContactTag,
  CreateContactRequest,
  Customer360,
  UpdateContactRequest,
} from "../types/contact.types";

const BASE = "/companies";

export const ContactService = {
  async list(companyId: string): Promise<Contact[]> {
    const response = await api.get<Contact[]>(`${BASE}/${companyId}/contacts`);
    return response.data;
  },

  async findById(companyId: string, id: string): Promise<Contact> {
    const response = await api.get<Contact>(`${BASE}/${companyId}/contacts/${id}`);
    return response.data;
  },

  async create(companyId: string, data: CreateContactRequest): Promise<Contact> {
    const response = await api.post<Contact>(`${BASE}/${companyId}/contacts`, data);
    return response.data;
  },

  async update(companyId: string, id: string, data: UpdateContactRequest): Promise<Contact> {
    const response = await api.put<Contact>(`${BASE}/${companyId}/contacts/${id}`, data);
    return response.data;
  },

  async delete(companyId: string, id: string): Promise<void> {
    await api.delete(`${BASE}/${companyId}/contacts/${id}`);
  },

  async search(companyId: string, query: string, limit = 10): Promise<Contact[]> {
    const response = await api.get<Contact[]>(`${BASE}/${companyId}/contacts/search`, {
      params: { q: query, limit },
    });
    return response.data;
  },

  async customer360(companyId: string, id: string): Promise<Customer360> {
    const response = await api.get<Customer360>(`${BASE}/${companyId}/contacts/${id}/360`);
    return response.data;
  },

  async profile(companyId: string, id: string): Promise<ContactProfile> {
    const response = await api.get<ContactProfile>(`${BASE}/${companyId}/contacts/${id}/profile`);
    return response.data;
  },

  async updateProfile(
    companyId: string,
    id: string,
    data: ContactProfileRequest,
  ): Promise<ContactProfile> {
    const response = await api.put<ContactProfile>(
      `${BASE}/${companyId}/contacts/${id}/profile`,
      data,
    );
    return response.data;
  },

  /** Substitui todas as etiquetas do cliente; nome novo cria a etiqueta. */
  async setTags(companyId: string, id: string, names: string[]): Promise<ContactTag[]> {
    const response = await api.put<ContactTag[]>(`${BASE}/${companyId}/contacts/${id}/tags`, {
      names,
    });
    return response.data;
  },

  async listTags(companyId: string): Promise<ContactTag[]> {
    const response = await api.get<ContactTag[]>(`${BASE}/${companyId}/contact-tags`);
    return response.data;
  },
};
