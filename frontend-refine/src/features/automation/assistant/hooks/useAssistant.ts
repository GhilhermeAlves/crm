import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import api from "@/lib/api";
import { aiErrorMessage } from "@/features/automation/ai/services/ai.service";
import type {
  AskedQuestion,
  AssistantCard,
  AssistantHistory,
  AssistantReport,
  AssistantToday,
  DismissKind,
  QuestionFilter,
  ReportPeriod,
} from "../types/assistant.types";

const BASE = "/ai/assistant";
const KEY = ["ai", "assistant"] as const;

export const AssistantService = {
  today: async () => (await api.get<AssistantToday>(`${BASE}/today`)).data,
  growth: async () => (await api.get<AssistantCard[]>(`${BASE}/growth`)).data,
  dismiss: async (key: string, kind: DismissKind) => {
    await api.post(`${BASE}/dismissals`, { key, kind });
  },
  report: async (period: ReportPeriod, back: number) =>
    (await api.get<AssistantReport>(`${BASE}/report`, { params: { period, back } })).data,
  questions: async (filter: QuestionFilter) =>
    (await api.get<AskedQuestion[]>(`${BASE}/questions`, { params: { filter } })).data,
  feedback: async (messageId: string, value: "LIKE" | "DISLIKE" | null) => {
    await api.post(`${BASE}/messages/${messageId}/feedback`, { value });
  },
  history: async () => (await api.get<AssistantHistory>(`${BASE}/history`)).data,
  authorizeHistory: async () =>
    (await api.post<AssistantHistory>(`${BASE}/history/authorize`)).data,
  decideSuggestion: async (id: string, approve: boolean, answer?: string) => {
    await api.post(`${BASE}/history/suggestions/${id}/decision`, { approve, answer });
  },
};

const onError = (error: Error) => {
  toast.error(aiErrorMessage(error));
};

export function useAssistantToday(enabled = true) {
  return useQuery({
    queryKey: [...KEY, "today"],
    queryFn: AssistantService.today,
    enabled,
    staleTime: 60_000,
  });
}

export function useAssistantGrowth() {
  return useQuery({ queryKey: [...KEY, "growth"], queryFn: AssistantService.growth });
}

export function useDismissItem() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ key, kind }: { key: string; kind: DismissKind }) =>
      AssistantService.dismiss(key, kind),
    onError,
    onSuccess: (_data, { kind }) => {
      queryClient.invalidateQueries({ queryKey: [...KEY, "today"] });
      queryClient.invalidateQueries({ queryKey: [...KEY, "growth"] });
      toast.success(
        kind === "SNOOZE"
          ? "Volta a aparecer amanhã, se ainda fizer sentido."
          : kind === "MUTE"
            ? "Esta sugestão não aparece mais para você."
            : "Dispensado por 7 dias.",
      );
    },
  });
}

export function useAssistantReport(period: ReportPeriod, back: number) {
  return useQuery({
    queryKey: [...KEY, "report", period, back],
    queryFn: () => AssistantService.report(period, back),
  });
}

export function useAskedQuestions(filter: QuestionFilter) {
  return useQuery({
    queryKey: [...KEY, "questions", filter],
    queryFn: () => AssistantService.questions(filter),
  });
}

export function useMessageFeedback() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, value }: { id: string; value: "LIKE" | "DISLIKE" | null }) =>
      AssistantService.feedback(id, value),
    onError,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: [...KEY, "questions"] });
      // Voltar à conversa mostra a avaliação já gravada.
      queryClient.invalidateQueries({ queryKey: ["ai", "conversations"] });
    },
  });
}

export function useAssistantHistory(enabled: boolean) {
  return useQuery({
    queryKey: [...KEY, "history"],
    queryFn: AssistantService.history,
    enabled,
  });
}

export function useAuthorizeHistory() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: AssistantService.authorizeHistory,
    onError,
    onSuccess: (data) => {
      queryClient.setQueryData([...KEY, "history"], data);
      toast.success("Leitura concluída. Revise as sugestões uma a uma.");
    },
    onSettled: () => {
      queryClient.invalidateQueries({ queryKey: [...KEY, "history"] });
      queryClient.invalidateQueries({ queryKey: ["ai", "wallet"] });
    },
  });
}

export function useDecideSuggestion() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, approve, answer }: { id: string; approve: boolean; answer?: string }) =>
      AssistantService.decideSuggestion(id, approve, answer),
    onError,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: [...KEY, "history"] }),
  });
}
