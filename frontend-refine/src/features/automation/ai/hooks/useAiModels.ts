import { useQuery } from "@tanstack/react-query";
import api from "@/lib/api";
import { MODELS } from "@/features/automation/agents/types/agents.types";

export const AI_MODELS_KEY = ["ai", "credentials", "models"] as const;

export type AiModelOptions = { models: string[]; fromKey: boolean };

/** Modelos suportados que a chave de IA da empresa acessa (conferido na OpenAI). */
export function useAiModels() {
  return useQuery({
    queryKey: AI_MODELS_KEY,
    queryFn: async () => (await api.get<AiModelOptions>("/ai/credentials/models")).data,
    staleTime: 5 * 60 * 1000,
  });
}

/** Opções do combobox: as da chave (ou a lista suportada) e o valor atual, se estiver fora dela. */
export function modelChoices(models: string[] | undefined, current?: string | null): string[] {
  const list = models && models.length > 0 ? [...models] : [...MODELS];
  return current && !list.includes(current) ? [current, ...list] : list;
}
