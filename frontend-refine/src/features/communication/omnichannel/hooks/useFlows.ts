import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { FlowService } from "../services/flow.service";
import type { FlowRequest } from "../types/flow.types";

const FLOWS_KEY = ["omnichannel", "flows"];
const runKey = (conversationId: string | null) => [
  "omnichannel",
  "conversation",
  conversationId,
  "flow",
];

export function useFlows(enabled = true) {
  return useQuery({ queryKey: FLOWS_KEY, queryFn: () => FlowService.list(), enabled });
}

type FlowChange =
  { type: "save"; id?: string; request: FlowRequest } | { type: "delete"; id: string };

export function useChangeFlow() {
  const queryClient = useQueryClient();
  return useMutation<unknown, Error, FlowChange>({
    mutationFn: (change) =>
      change.type === "save"
        ? FlowService.save(change.request, change.id)
        : FlowService.remove(change.id),
    onSuccess: (_data, change) => {
      queryClient.invalidateQueries({ queryKey: FLOWS_KEY });
      toast.success(change.type === "save" ? "Fluxo salvo." : "Fluxo removido.");
    },
    onError: (error) => toast.error(error.message || "Não foi possível salvar o fluxo."),
  });
}

/** Fluxo rodando na conversa; atualiza sozinho enquanto houver um. */
export function useConversationFlow(conversationId: string | null) {
  return useQuery({
    queryKey: runKey(conversationId),
    queryFn: () => FlowService.current(conversationId as string),
    enabled: !!conversationId,
    refetchInterval: (query) => (query.state.data ? 15_000 : false),
  });
}

export function useStartFlow(conversationId: string) {
  const queryClient = useQueryClient();
  return useMutation<unknown, Error, string>({
    mutationFn: (flowId) => FlowService.start(conversationId, flowId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversation", conversationId] });
      toast.success("Fluxo iniciado.");
    },
    onError: (error) => toast.error(error.message || "Não foi possível iniciar o fluxo."),
  });
}

export function useStopFlow(conversationId: string) {
  const queryClient = useQueryClient();
  return useMutation<unknown, Error, void>({
    mutationFn: () => FlowService.stop(conversationId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["omnichannel", "conversation", conversationId] });
      toast.success("Fluxo parado.");
    },
    onError: (error) => toast.error(error.message || "Não foi possível parar o fluxo."),
  });
}
