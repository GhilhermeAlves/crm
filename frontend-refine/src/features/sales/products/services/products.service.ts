import api from "@/lib/api";
import type { ProductDetails, ProductImportResult } from "../types";

const base = (companyId: string) => `/companies/${companyId}/catalog`;

export const ProductsService = {
  async listDetails(companyId: string): Promise<ProductDetails[]> {
    const r = await api.get<ProductDetails[]>(`${base(companyId)}/product-details`);
    return r.data;
  },

  async saveDetails(companyId: string, details: ProductDetails): Promise<ProductDetails> {
    const r = await api.put<ProductDetails>(
      `${base(companyId)}/${details.itemId}/details`,
      details,
    );
    return r.data;
  },

  async remove(companyId: string, itemId: string): Promise<void> {
    await api.delete(`${base(companyId)}/${itemId}`);
  },

  async importFile(companyId: string, file: File): Promise<ProductImportResult> {
    const form = new FormData();
    form.append("file", file);
    const r = await api.post<ProductImportResult>(`${base(companyId)}/products/import`, form, {
      headers: { "Content-Type": "multipart/form-data" },
    });
    return r.data;
  },
};

export function apiMessage(err: unknown, fallback: string): string {
  const data = (err as { response?: { data?: { message?: string } } })?.response?.data;
  return data?.message ?? fallback;
}
