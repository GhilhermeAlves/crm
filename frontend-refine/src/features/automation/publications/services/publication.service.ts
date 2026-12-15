import api from "@/lib/api";
import type {
  Publication,
  PublicationCounts,
  UpsertPublicationRequest,
} from "../types/publication.types";

const BASE = "/companies";

export const PublicationService = {
  async list(
    companyId: string,
    params?: { status?: string; from?: string; to?: string; q?: string },
  ): Promise<Publication[]> {
    const response = await api.get<Publication[]>(`${BASE}/${companyId}/publications`, { params });
    return response.data;
  },
  async counts(
    companyId: string,
    params?: { from?: string; to?: string },
  ): Promise<PublicationCounts> {
    const response = await api.get<PublicationCounts>(`${BASE}/${companyId}/publications/counts`, {
      params,
    });
    return response.data;
  },
  async getById(companyId: string, id: string): Promise<Publication> {
    const response = await api.get<Publication>(`${BASE}/${companyId}/publications/${id}`);
    return response.data;
  },
  async create(companyId: string, data: UpsertPublicationRequest): Promise<Publication> {
    const response = await api.post<Publication>(`${BASE}/${companyId}/publications`, data);
    return response.data;
  },
  async update(
    companyId: string,
    id: string,
    data: UpsertPublicationRequest,
  ): Promise<Publication> {
    const response = await api.put<Publication>(`${BASE}/${companyId}/publications/${id}`, data);
    return response.data;
  },
  async delete(companyId: string, id: string): Promise<void> {
    await api.delete(`${BASE}/${companyId}/publications/${id}`);
  },
  async publishNow(companyId: string, id: string): Promise<Publication> {
    const response = await api.post<Publication>(`${BASE}/${companyId}/publications/${id}/publish`);
    return response.data;
  },
  async uploadMedia(
    companyId: string,
    file: File,
    meta?: { width?: number; height?: number; durationSeconds?: number; publicationId?: string },
  ) {
    const form = new FormData();
    form.append("file", file);
    if (meta?.width) form.append("width", String(meta.width));
    if (meta?.height) form.append("height", String(meta.height));
    if (meta?.durationSeconds) form.append("durationSeconds", String(meta.durationSeconds));
    if (meta?.publicationId) form.append("publicationId", meta.publicationId);
    const response = await api.post(`${BASE}/${companyId}/publications/media`, form, {
      headers: { "Content-Type": "multipart/form-data" },
    });
    return response.data as import("../types/publication.types").PublicationMedia;
  },
};
