import { useMutation, useQuery } from "@tanstack/react-query";
import { useMutationDefaults } from "@/lib/query/mutation-utils";
import { t } from "@/i18n";
import { DetailsService, OpportunityService } from "../services/pipeline.service";
import type { ItemChange, UpdateOpportunityRequest } from "../types/pipeline.types";

const affected = (companyId: string | null) => [
  ["opportunities", companyId],
  ["customer360", companyId],
];

/** Mesmo prefixo das oportunidades: toda mudança atualiza a ficha aberta. */
export function useOpportunityDetails(companyId: string | null, id: string) {
  return useQuery({
    queryKey: ["opportunities", companyId, "details", id],
    queryFn: () => DetailsService.find(companyId as string, id),
    enabled: !!companyId,
  });
}

export function useUpdateOpportunity(companyId: string | null, id: string) {
  const { onSuccess, onError } = useMutationDefaults();
  return useMutation({
    mutationFn: (data: UpdateOpportunityRequest) =>
      OpportunityService.update(companyId as string, id, data),
    onSuccess: onSuccess({
      successMessage: t("funnel.detail.saved"),
      invalidateKeys: affected(companyId),
    }),
    onError: onError({ errorMessage: t("funnel.detail.saveError") }),
  });
}

export function useChangeItem(companyId: string | null, id: string) {
  const { onSuccess, onError } = useMutationDefaults();
  return useMutation({
    mutationFn: (change: ItemChange) => DetailsService.changeItem(companyId as string, id, change),
    onSuccess: onSuccess({
      successMessage: t("funnel.items.saved"),
      invalidateKeys: affected(companyId),
    }),
    onError: onError({ errorMessage: t("funnel.items.error") }),
  });
}
