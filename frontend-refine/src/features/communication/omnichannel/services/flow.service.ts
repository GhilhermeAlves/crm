import api from "@/lib/api";
import type { Flow, FlowRequest, FlowRun } from "../types/flow.types";

const BASE = "/omnichannel";

export const FlowService = {
  async list(): Promise<Flow[]> {
    return (await api.get<Flow[]>(`${BASE}/flows`)).data;
  },

  async save(request: FlowRequest, id?: string): Promise<Flow> {
    const response = id
      ? await api.put<Flow>(`${BASE}/flows/${id}`, request)
      : await api.post<Flow>(`${BASE}/flows`, request);
    return response.data;
  },

  async remove(id: string): Promise<void> {
    await api.delete(`${BASE}/flows/${id}`);
  },

  /** Fluxo em andamento na conversa, ou null (204). */
  async current(conversationId: string): Promise<FlowRun | null> {
    const response = await api.get<FlowRun | "">(`${BASE}/inbox/${conversationId}/flow`);
    return response.status === 204 || !response.data ? null : response.data;
  },

  async start(conversationId: string, flowId: string): Promise<FlowRun> {
    return (await api.post<FlowRun>(`${BASE}/inbox/${conversationId}/flow`, { flowId })).data;
  },

  async stop(conversationId: string): Promise<void> {
    await api.delete(`${BASE}/inbox/${conversationId}/flow`);
  },
};
