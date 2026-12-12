import api from "@/lib/api";
import type {
  Conclusion,
  EntryRule,
  ItemChange,
  OpportunityDetails,
  EntryRuleResponse,
  NewLeads,
  OpportunityEvent,
  OpportunityReason,
  ReasonKind,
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

  async remove(companyId: string, id: string): Promise<void> {
    await api.delete(`${BASE}/${companyId}/pipelines/${id}`);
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

  async conclude(
    companyId: string,
    { kind, id, reasonId, note }: Conclusion,
  ): Promise<Opportunity> {
    const url = `${BASE}/${companyId}/opportunities/${id}`;
    const response =
      kind === "WON"
        ? await api.post<Opportunity>(`${url}/won`, { reasonId, note })
        : await api.post<Opportunity>(`${url}/lost`, { reasonId, lossReason: note });
    return response.data;
  },

  async reopen(companyId: string, id: string): Promise<Opportunity> {
    const response = await api.post<Opportunity>(`${BASE}/${companyId}/opportunities/${id}/reopen`);
    return response.data;
  },

  async events(companyId: string, id: string): Promise<OpportunityEvent[]> {
    const response = await api.get<OpportunityEvent[]>(
      `${BASE}/${companyId}/opportunities/${id}/events`,
    );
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

export const ReasonService = {
  async list(companyId: string, kind: ReasonKind): Promise<OpportunityReason[]> {
    const response = await api.get<OpportunityReason[]>(
      `${BASE}/${companyId}/opportunity-reasons/${kind}`,
    );
    return response.data;
  },

  async create(companyId: string, kind: ReasonKind, name: string): Promise<void> {
    await api.post(`${BASE}/${companyId}/opportunity-reasons/${kind}`, { name });
  },

  async rename(companyId: string, kind: ReasonKind, id: string, name: string): Promise<void> {
    await api.put(`${BASE}/${companyId}/opportunity-reasons/${kind}/${id}`, { name });
  },

  async delete(companyId: string, kind: ReasonKind, id: string): Promise<void> {
    await api.delete(`${BASE}/${companyId}/opportunity-reasons/${kind}/${id}`);
  },
};

export const LeadEntryService = {
  async rule(companyId: string, pipelineId: string): Promise<EntryRuleResponse> {
    const response = await api.get<EntryRuleResponse>(
      `${BASE}/${companyId}/pipelines/${pipelineId}/entry-rules`,
    );
    return response.data;
  },

  async saveRule(companyId: string, pipelineId: string, rule: EntryRule): Promise<void> {
    await api.put(`${BASE}/${companyId}/pipelines/${pipelineId}/entry-rules`, rule);
  },

  async newLeads(companyId: string, pipelineId: string, limit: number): Promise<NewLeads> {
    const response = await api.get<NewLeads>(`${BASE}/${companyId}/pipelines/${pipelineId}/leads`, {
      params: { limit },
    });
    return response.data;
  },

  async convert(
    companyId: string,
    pipelineId: string,
    leadId: string,
    data: { title: string; value: number | null },
  ): Promise<void> {
    await api.post(`${BASE}/${companyId}/pipelines/${pipelineId}/leads/${leadId}/convert`, data);
  },
};

export const DetailsService = {
  async find(companyId: string, id: string): Promise<OpportunityDetails> {
    const response = await api.get<OpportunityDetails>(
      `${BASE}/${companyId}/opportunities/${id}/details`,
    );
    return response.data;
  },

  async changeItem(companyId: string, id: string, change: ItemChange): Promise<void> {
    const url = `${BASE}/${companyId}/opportunities/${id}/items`;
    if (change.type === "remove") {
      await api.delete(`${url}/${change.id}`);
      return;
    }
    const { quantity, unitPrice } = change;
    if (change.type === "add") {
      await api.post(url, { catalogItemId: change.catalogItemId, quantity, unitPrice });
      return;
    }
    await api.put(`${url}/${change.id}`, { quantity, unitPrice });
  },
};
