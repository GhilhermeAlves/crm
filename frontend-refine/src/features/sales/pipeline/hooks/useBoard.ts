import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { t } from "@/i18n";
import { BoardService } from "../services/pipeline.service";
import type { Board, BoardCard, BoardFilters, PipelineSettings } from "../types/pipeline.types";
import { moveCard } from "../utils/board";

export function useBoard(
  companyId: string | null,
  pipelineId: string | null,
  filters: BoardFilters,
  limit: number,
) {
  return useQuery({
    // Mesmo prefixo das oportunidades: toda mudança nelas atualiza o quadro.
    queryKey: ["opportunities", companyId, pipelineId, "board", filters, limit],
    queryFn: () =>
      BoardService.board(companyId as string, pipelineId as string, { ...filters, limit }),
    enabled: !!companyId && !!pipelineId,
    placeholderData: keepPreviousData,
  });
}

export type MoveCardInput = {
  card: Pick<BoardCard, "id" | "stageId">;
  stageId: string;
  afterId?: string;
};

/** Move na hora; se o servidor recusar, o cartão volta para onde estava. */
export function useMoveCard(companyId: string | null, pipelineId: string | null) {
  const queryClient = useQueryClient();
  const boards = ["opportunities", companyId, pipelineId, "board"];
  return useMutation({
    mutationFn: ({ card, stageId, afterId }: MoveCardInput) =>
      BoardService.moveTo(companyId as string, card.id, {
        stageId,
        fromStageId: card.stageId,
        afterId,
      }),
    onMutate: async ({ card, stageId, afterId }) => {
      await queryClient.cancelQueries({ queryKey: boards });
      const before = queryClient.getQueriesData<Board>({ queryKey: boards });
      queryClient.setQueriesData<Board>(
        { queryKey: boards },
        (board) => board && moveCard(board, card.id, stageId, afterId),
      );
      return { before };
    },
    onSuccess: (_, { card, stageId }) => {
      if (card.stageId !== stageId) toast.success(t("funnel.moved"));
    },
    onError: (error: Error, _, context) => {
      context?.before.forEach(([key, board]) => queryClient.setQueryData(key, board));
      toast.error(error.message || t("funnel.moveError"));
    },
    onSettled: () => {
      queryClient.invalidateQueries({ queryKey: ["opportunities", companyId] });
      queryClient.invalidateQueries({ queryKey: ["customer360", companyId] });
    },
  });
}

export function useOpportunityAssignees(companyId: string | null) {
  return useQuery({
    queryKey: ["opportunity-assignees", companyId],
    queryFn: () => BoardService.assignees(companyId as string),
    enabled: !!companyId,
    staleTime: 60_000,
  });
}

export function usePipelineSettings(companyId: string | null, pipelineId: string) {
  return useQuery({
    queryKey: ["pipelines", companyId, pipelineId, "settings"],
    queryFn: () => BoardService.settings(companyId as string, pipelineId),
    enabled: !!companyId,
    // O formulário parte do que está gravado agora, não de uma cópia antiga.
    gcTime: 0,
    staleTime: Infinity,
  });
}

export function useSavePipelineSettings(companyId: string | null, pipelineId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (data: PipelineSettings) =>
      BoardService.saveSettings(companyId as string, pipelineId, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["pipelines", companyId] });
      queryClient.invalidateQueries({ queryKey: ["opportunities", companyId] });
      toast.success(t("funnel.settings.saved"));
    },
    onError: (error: Error) => toast.error(error.message || t("funnel.settings.error")),
  });
}
