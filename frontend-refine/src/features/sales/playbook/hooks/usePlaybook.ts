import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { t } from "@/i18n";
import { PlaybookService } from "../services/playbook.service";
import type { Playbook } from "../types/playbook.types";

export function usePlaybook(companyId: string | null, pipelineId: string | null) {
  return useQuery({
    queryKey: ["playbook", companyId, pipelineId],
    queryFn: () => PlaybookService.find(companyId as string, pipelineId as string),
    enabled: !!companyId && !!pipelineId,
    // O editor parte do que está gravado agora e não troca enquanto a pessoa escreve.
    gcTime: 0,
    staleTime: Infinity,
  });
}

export function useSavePlaybook(companyId: string | null, pipelineId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (playbook: Playbook) =>
      PlaybookService.save(companyId as string, pipelineId, playbook),
    onSuccess: (saved) => {
      queryClient.setQueryData(["playbook", companyId, pipelineId], saved);
      queryClient.invalidateQueries({ queryKey: ["opportunities", companyId] });
      toast.success(t("playbook.saved"));
    },
    onError: (error: Error) => toast.error(error.message || t("playbook.saveError")),
  });
}

/** Mesmo prefixo das oportunidades: mudar de etapa atualiza o guia. */
export function useSalesGuide(companyId: string | null, opportunityId: string) {
  return useQuery({
    queryKey: ["opportunities", companyId, "guide", opportunityId],
    queryFn: () => PlaybookService.guide(companyId as string, opportunityId),
    enabled: !!companyId,
  });
}

export function useCheckStep(companyId: string | null, opportunityId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ itemId, done }: { itemId: string; done: boolean }) =>
      PlaybookService.check(companyId as string, opportunityId, itemId, done),
    onError: (error: Error) => toast.error(error.message || t("playbook.checkError")),
    // Também no erro: a oportunidade pode ter mudado de etapa.
    onSettled: () => queryClient.invalidateQueries({ queryKey: ["opportunities", companyId] }),
  });
}
