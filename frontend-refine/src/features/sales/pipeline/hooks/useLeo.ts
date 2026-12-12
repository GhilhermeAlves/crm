import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { t } from "@/i18n";
import { LeoService } from "../services/leo.service";

export function usePipelineAiGuide(companyId: string | null, pipelineId: string | null) {
  return useQuery({
    queryKey: ["pipelines", companyId, pipelineId, "ai-guide"],
    queryFn: () => LeoService.guide(companyId as string, pipelineId as string),
    enabled: !!companyId && !!pipelineId,
  });
}

export function useSavePipelineAiGuide(companyId: string | null, pipelineId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (content: string) =>
      LeoService.saveGuide(companyId as string, pipelineId as string, content),
    onSuccess: (saved) => {
      queryClient.setQueryData(["pipelines", companyId, pipelineId, "ai-guide"], saved);
      toast.success(t("leo.guide.saved"));
    },
    onError: (error: Error) => toast.error(error.message || t("leo.guide.saveError")),
  });
}

export function useNextStep(companyId: string | null, opportunityId: string) {
  return useMutation({
    mutationFn: () => LeoService.nextStep(companyId as string, opportunityId),
  });
}
