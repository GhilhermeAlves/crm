import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { t } from "@/i18n";
import { LeadEntryService } from "../services/pipeline.service";
import type { EntryRule } from "../types/pipeline.types";

const REFRESH_MS = 60_000;

/** Mesmo prefixo dos leads: toda mudança neles atualiza a coluna. */
export function useNewLeads(
  companyId: string | null,
  pipelineId: string | null,
  limit: number,
  enabled: boolean,
) {
  return useQuery({
    queryKey: ["leads", companyId, "waiting", pipelineId, limit],
    queryFn: () => LeadEntryService.newLeads(companyId as string, pipelineId as string, limit),
    enabled: enabled && !!companyId && !!pipelineId,
    placeholderData: keepPreviousData,
    refetchInterval: REFRESH_MS,
  });
}

export function useConvertLead(companyId: string | null, pipelineId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ leadId, ...data }: { leadId: string; title: string; value: number | null }) =>
      LeadEntryService.convert(companyId as string, pipelineId as string, leadId, data),
    onSuccess: () => toast.success(t("funnel.leads.converted")),
    onError: (error: Error) => toast.error(error.message || t("funnel.leads.convertError")),
    // Também no erro: outra pessoa pode ter tirado o lead da fila.
    onSettled: () => {
      queryClient.invalidateQueries({ queryKey: ["leads", companyId] });
      queryClient.invalidateQueries({ queryKey: ["opportunities", companyId] });
      queryClient.invalidateQueries({ queryKey: ["customer360", companyId] });
    },
  });
}

export function useEntryRule(companyId: string, pipelineId: string) {
  return useQuery({
    queryKey: ["pipelines", companyId, pipelineId, "entry-rule"],
    queryFn: () => LeadEntryService.rule(companyId, pipelineId),
    // O formulário parte do que está gravado agora.
    gcTime: 0,
    staleTime: Infinity,
  });
}

export function useSaveEntryRule(companyId: string, pipelineId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (rule: EntryRule) => LeadEntryService.saveRule(companyId, pipelineId, rule),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["pipelines", companyId, pipelineId] });
      toast.success(t("funnel.entry.saved"));
    },
    onError: (error: Error) => toast.error(error.message || t("funnel.entry.error")),
  });
}
