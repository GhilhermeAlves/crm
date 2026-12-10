import api from "@/lib/api";
import type {
  Board,
  BoardFilters,
  MoveTarget,
  PipelineSettings,
  Opportunity,
  OpportunityHistory,
  Pipeline,
  PipelineMetrics,
  CreatePipelineRequest,
  CreateOpportunityRequest,
  UpdateOpportunityRequest,
} from "../types/pipeline.types";

const BASE = "/companies";

export const PipelineService = {
  async list(companyId: string): Promise<Pipeline[]> {
    const response = await api.get<Pipeline[]>(`${BASE}/${companyId}/pipelines`);
    return response.data;
  },

  async findById(companyId: string, id: string): Promise<Pipeline> {
    const response = await api.get<Pipeline>(`${BASE}/${companyId}/pipelines/${id}`);
    return response.data;
  },

  async create(companyId: string, data: CreatePipelineRequest): Promise<Pipeline> {
    const response = await api.post<Pipeline>(`${BASE}/${companyId}/pipelines`, data);
    return response.data;
  },

  async metrics(companyId: string, pipelineId: string): Promise<PipelineMetrics> {
    const response = await api.get<PipelineMetrics>(
      `${BASE}/${companyId}/pipelines/${pipelineId}/metrics`,
    );
    return response.data;
  },
};

export const BoardService = {
  async board(
    companyId: string,
    pipelineId: string,
    params: BoardFilters & { limit: number },
  ): Promise<Board> {
    const response = await api.get<Board>(`${BASE}/${companyId}/pipelines/${pipelineId}/board`, {
      params,
    });
    return response.data;
  },

  async settings(companyId: string, pipelineId: string): Promise<PipelineSettings> {
    const response = await api.get<PipelineSettings>(
      `${BASE}/${companyId}/pipelines/${pipelineId}/settings`,
    );
    return response.data;
  },

  async saveSettings(
    companyId: string,
    pipelineId: string,
    data: PipelineSettings,
  ): Promise<PipelineSettings> {
    const response = await api.put<PipelineSettings>(
      `${BASE}/${companyId}/pipelines/${pipelineId}/settings`,
      data,
    );
    return response.data;
  },

  async assignees(companyId: string): Promise<{ id: string; name: string }[]> {
    const response = await api.get<{ id: string; name: string }[]>(
      `${BASE}/${companyId}/opportunities/assignees`,
    );
    return response.data;
  },

  async moveTo(companyId: string, id: string, target: MoveTarget): Promise<Opportunity> {
    const response = await api.post<Opportunity>(
      `${BASE}/${companyId}/opportunities/${id}/move`,
      target,
    );
    return response.data;
  },
};

export const OpportunityService = {
  async listByPipeline(companyId: string, pipelineId: string): Promise<Opportunity[]> {
    const response = await api.get<Opportunity[]>(
      `${BASE}/${companyId}/pipelines/${pipelineId}/opportunities`,
    );
    return response.data;
  },

  async findById(companyId: string, id: string): Promise<Opportunity> {
    const response = await api.get<Opportunity>(`${BASE}/${companyId}/opportunities/${id}`);
    return response.data;
  },

  async create(
    companyId: string,
    pipelineId: string,
    data: CreateOpportunityRequest,
  ): Promise<Opportunity> {
    const response = await api.post<Opportunity>(
      `${BASE}/${companyId}/pipelines/${pipelineId}/opportunities`,
      data,
    );
    return response.data;
  },

  async update(
    companyId: string,
    id: string,
    data: UpdateOpportunityRequest,
  ): Promise<Opportunity> {
    const response = await api.put<Opportunity>(`${BASE}/${companyId}/opportunities/${id}`, data);
    return response.data;
  },

  async markWon(companyId: string, id: string): Promise<Opportunity> {
    const response = await api.post<Opportunity>(`${BASE}/${companyId}/opportunities/${id}/won`);
    return response.data;
  },

  async markLost(companyId: string, id: string, lossReason: string): Promise<Opportunity> {
    const response = await api.post<Opportunity>(`${BASE}/${companyId}/opportunities/${id}/lost`, {
      lossReason,
    });
    return response.data;
  },

  async delete(companyId: string, id: string): Promise<void> {
    await api.delete(`${BASE}/${companyId}/opportunities/${id}`);
  },

  async history(companyId: string, id: string): Promise<OpportunityHistory[]> {
    const response = await api.get<OpportunityHistory[]>(
      `${BASE}/${companyId}/opportunities/${id}/history`,
    );
    return response.data;
  },
};
