import api from "@/lib/api";

export type PipelineAiGuide = { content: string; updatedAt: string | null };
export type NextStepSuggestion = { suggestion: string; usedGuide: boolean; messages: number };

const BASE = "/companies";

/** Léo do pipeline: documentação por pipeline e próximo passo de cada negócio. */
export const LeoService = {
  async guide(companyId: string, pipelineId: string): Promise<PipelineAiGuide> {
    const response = await api.get<PipelineAiGuide>(
      `${BASE}/${companyId}/pipelines/${pipelineId}/ai-guide`,
    );
    return response.data;
  },

  async saveGuide(
    companyId: string,
    pipelineId: string,
    content: string,
  ): Promise<PipelineAiGuide> {
    const response = await api.put<PipelineAiGuide>(
      `${BASE}/${companyId}/pipelines/${pipelineId}/ai-guide`,
      { content, updatedAt: null },
    );
    return response.data;
  },

  async nextStep(companyId: string, opportunityId: string): Promise<NextStepSuggestion> {
    const response = await api.post<NextStepSuggestion>(
      `${BASE}/${companyId}/opportunities/${opportunityId}/next-step`,
    );
    return response.data;
  },
};
