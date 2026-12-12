import api from "@/lib/api";
import type { Playbook, SalesGuide } from "../types/playbook.types";

const BASE = "/companies";

export const PlaybookService = {
  async find(companyId: string, pipelineId: string): Promise<Playbook> {
    const response = await api.get<Playbook>(
      `${BASE}/${companyId}/pipelines/${pipelineId}/playbook`,
    );
    return response.data;
  },

  async save(companyId: string, pipelineId: string, playbook: Playbook): Promise<Playbook> {
    const response = await api.put<Playbook>(
      `${BASE}/${companyId}/pipelines/${pipelineId}/playbook`,
      playbook,
    );
    return response.data;
  },

  /** Sugestão da IA para uma etapa; não grava nada. */
  async aiDraft(
    companyId: string,
    pipelineId: string,
    request: { stageId: string; instruction?: string; current: string[] },
  ): Promise<{ questions: string[]; steps: string[] }> {
    const response = await api.post<{ questions: string[]; steps: string[] }>(
      `${BASE}/${companyId}/pipelines/${pipelineId}/playbook/ai-draft`,
      request,
    );
    return response.data;
  },

  async guide(companyId: string, opportunityId: string): Promise<SalesGuide> {
    const response = await api.get<SalesGuide>(
      `${BASE}/${companyId}/opportunities/${opportunityId}/playbook`,
    );
    return response.data;
  },

  async check(
    companyId: string,
    opportunityId: string,
    itemId: string,
    done: boolean,
  ): Promise<void> {
    await api.put(`${BASE}/${companyId}/opportunities/${opportunityId}/checklist/${itemId}`, {
      done,
    });
  },
};
