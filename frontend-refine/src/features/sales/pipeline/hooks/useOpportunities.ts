import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { t } from "@/i18n";
import type { ReasonChange } from "@/components/common/ReasonList";
import { OpportunityService, ReasonService } from "../services/pipeline.service";
import type { Conclusion, CreateOpportunityRequest, ReasonKind } from "../types/pipeline.types";

export function useOpportunities(companyId: string | null, pipelineId: string | null) {
  return useQuery({
    queryKey: ["opportunities", companyId, pipelineId],
    queryFn: () => OpportunityService.listByPipeline(companyId as string, pipelineId as string),
    enabled: !!companyId && !!pipelineId,
  });
}

function invalidateOpportunities(
  queryClient: ReturnType<typeof useQueryClient>,
  companyId: string | null,
  pipelineId?: string,
) {
  queryClient.invalidateQueries({ queryKey: ["opportunities", companyId] });
  queryClient.invalidateQueries({ queryKey: ["customer360", companyId] });
  // Quem ganhou oportunidade sai da coluna de novos leads.
  queryClient.invalidateQueries({ queryKey: ["leads", companyId] });
  if (pipelineId) {
    queryClient.invalidateQueries({
      queryKey: ["opportunities", companyId, pipelineId],
    });
  }
}

export function useCreateOpportunity(companyId: string | null, pipelineId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (data: CreateOpportunityRequest) =>
      OpportunityService.create(companyId as string, pipelineId as string, data),
    onSuccess: () => {
      invalidateOpportunities(queryClient, companyId, pipelineId ?? undefined);
      toast.success("Oportunidade criada com sucesso");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao criar oportunidade");
    },
  });
}

export function useConcludeOpportunity(companyId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (conclusion: Conclusion) =>
      OpportunityService.conclude(companyId as string, conclusion),
    onSuccess: (_, { kind }) => {
      invalidateOpportunities(queryClient, companyId);
      toast.success(t(kind === "WON" ? "funnel.conclude.won" : "funnel.conclude.lost"));
    },
    onError: (error: Error) => {
      toast.error(error.message || t("funnel.conclude.error"));
    },
  });
}

export function useReopenOpportunity(companyId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => OpportunityService.reopen(companyId as string, id),
    onSuccess: () => {
      invalidateOpportunities(queryClient, companyId);
      toast.success(t("funnel.reopen.ok"));
    },
    onError: (error: Error) => {
      toast.error(error.message || t("funnel.reopen.error"));
    },
  });
}

/** Mesmo prefixo das oportunidades: toda mudança atualiza o histórico aberto. */
export function useOpportunityEvents(companyId: string | null, id: string) {
  return useQuery({
    queryKey: ["opportunities", companyId, "events", id],
    queryFn: () => OpportunityService.events(companyId as string, id),
    enabled: !!companyId,
  });
}

export function useOpportunityReasons(companyId: string | null, kind: ReasonKind) {
  return useQuery({
    queryKey: ["opportunity-reasons", companyId, kind],
    queryFn: () => ReasonService.list(companyId as string, kind),
    enabled: !!companyId,
  });
}

export function useChangeOpportunityReason(companyId: string | null, kind: ReasonKind) {
  const queryClient = useQueryClient();
  return useMutation<void, Error, ReasonChange>({
    mutationFn: (change) => {
      const company = companyId as string;
      if (change.type === "create") return ReasonService.create(company, kind, change.name);
      if (change.type === "rename")
        return ReasonService.rename(company, kind, change.id, change.name);
      return ReasonService.delete(company, kind, change.id);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["opportunity-reasons", companyId] });
      toast.success(t("toast.reason.ok"));
    },
    onError: (error) => {
      toast.error(error.message || t("toast.reason.error"));
    },
  });
}

export function useDeleteOpportunity(companyId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => OpportunityService.delete(companyId as string, id),
    onSuccess: () => {
      invalidateOpportunities(queryClient, companyId);
      toast.success("Oportunidade excluída");
    },
    onError: (error: Error) => {
      toast.error(error.message || "Erro ao excluir oportunidade");
    },
  });
}
