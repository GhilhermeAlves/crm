"use client";

import { useQuery } from "@tanstack/react-query";
import api from "@/lib/api";

/**
 * Conta que envia convites e formulários. Vem do canal de e-mail conectado em Canais
 * (`sourceChannelId`); sem canal, é a conta cadastrada antes na página antiga.
 */
export type CompanyMailSettings = {
  configured: boolean;
  email: string | null;
  senderName: string | null;
  host: string | null;
  port: number | null;
  hasPassword: boolean;
  updatedAt: string | null;
  sourceChannelId: string | null;
};

export const companyMailKey = (companyId: string | null | undefined) => [
  "company-mail-settings",
  companyId,
];

/** Só quem pode alterar a empresa lê a conta de envio (`company:update`). */
export function useCompanyMailSettings(companyId: string | null | undefined, enabled = true) {
  return useQuery({
    queryKey: companyMailKey(companyId),
    queryFn: async () =>
      (await api.get<CompanyMailSettings>(`/companies/${companyId}/mail-settings`)).data,
    enabled: Boolean(companyId) && enabled,
  });
}
