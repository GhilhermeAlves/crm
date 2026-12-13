import api from "@/lib/api";
import type {
  ConnectionRequest,
  ExecutionLog,
  ExternalConnection,
  InboundWebhook,
  InboundWebhookRequest,
  LogDirection,
  RunResult,
} from "../types/integrations.types";

const BASE = "/integrations";

export const IntegrationsService = {
  async listInbound() {
    return (await api.get<InboundWebhook[]>(`${BASE}/inbound-webhooks`)).data;
  },
  async getInbound(id: string) {
    return (await api.get<InboundWebhook>(`${BASE}/inbound-webhooks/${id}`)).data;
  },
  async createInbound(data: InboundWebhookRequest) {
    return (await api.post<InboundWebhook>(`${BASE}/inbound-webhooks`, data)).data;
  },
  async updateInbound(id: string, data: InboundWebhookRequest) {
    return (await api.put<InboundWebhook>(`${BASE}/inbound-webhooks/${id}`, data)).data;
  },
  async rotateInbound(id: string) {
    return (await api.post<InboundWebhook>(`${BASE}/inbound-webhooks/${id}/rotate`)).data;
  },
  async deleteInbound(id: string) {
    await api.delete(`${BASE}/inbound-webhooks/${id}`);
  },

  async listConnections() {
    return (await api.get<ExternalConnection[]>(`${BASE}/connections`)).data;
  },
  async saveConnection(data: ConnectionRequest, id?: string) {
    return id
      ? (await api.put<ExternalConnection>(`${BASE}/connections/${id}`, data)).data
      : (await api.post<ExternalConnection>(`${BASE}/connections`, data)).data;
  },
  async deleteConnection(id: string) {
    await api.delete(`${BASE}/connections/${id}`);
  },
  async testConnection(id: string, variables?: Record<string, unknown>) {
    return (
      await api.post<RunResult>(`${BASE}/connections/${id}/test`, { variavel: variables ?? {} })
    ).data;
  },
  async runInConversation(id: string, conversationId: string) {
    return (
      await api.post<RunResult>(`${BASE}/connections/${id}/run`, null, {
        params: { conversationId },
      })
    ).data;
  },

  async logs(direction?: LogDirection, page = 0) {
    return (
      await api.get<ExecutionLog[]>(`${BASE}/logs`, { params: { direction, page, size: 50 } })
    ).data;
  },
};

/** Endereço público do link de receber dados. */
export function inboundUrl(token: string) {
  const origin = typeof window === "undefined" ? "" : window.location.origin;
  return `${origin}/api/v1/public/flow-webhooks/${token}`;
}
