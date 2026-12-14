import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import api from "@/lib/api";

/** Regras do funil automático (agenda, orçamento e financeiro). Etapa nula = não move. */
export type PipelineAutomation = {
  enabled: boolean;
  appointmentStageId: string | null;
  attendedStageId: string | null;
  noShowStageId: string | null;
  noShowMarkLost: boolean;
  budgetApprovedStageId: string | null;
  budgetUpdatesValue: boolean;
  wonOnPayment: boolean;
};

const url = (companyId: string, pipelineId: string) =>
  `/companies/${companyId}/pipelines/${pipelineId}/automation`;

export function usePipelineAutomation(companyId: string, pipelineId: string) {
  return useQuery({
    queryKey: ["pipelines", companyId, pipelineId, "automation"],
    queryFn: async () => (await api.get<PipelineAutomation>(url(companyId, pipelineId))).data,
    gcTime: 0,
    staleTime: Infinity,
  });
}

export function useSavePipelineAutomation(companyId: string, pipelineId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (rule: PipelineAutomation) =>
      (await api.put<PipelineAutomation>(url(companyId, pipelineId), rule)).data,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["pipelines", companyId, pipelineId] });
      toast.success("Regras automáticas salvas.");
    },
    onError: (error: Error) => toast.error(error.message || "Não foi possível salvar as regras."),
  });
}
