import api from "@/lib/api";
import type {
  ApiKey,
  ApiPackage,
  McpSettings,
  OutboundEventGroup,
  OutboundWebhook,
  OutboundWebhookRequest,
} from "../types/platform.types";

const BASE = "/integrations";

export const PlatformService = {
  async catalog() {
    return (await api.get<OutboundEventGroup[]>(`${BASE}/outbound-webhooks/catalog`)).data;
  },
  async listWebhooks() {
    return (await api.get<OutboundWebhook[]>(`${BASE}/outbound-webhooks`)).data;
  },
  async saveWebhook(id: string | undefined, data: OutboundWebhookRequest) {
    return id
      ? (await api.put<OutboundWebhook>(`${BASE}/outbound-webhooks/${id}`, data)).data
      : (await api.post<OutboundWebhook>(`${BASE}/outbound-webhooks`, data)).data;
  },
  async rotateWebhookSecret(id: string) {
    return (await api.post<OutboundWebhook>(`${BASE}/outbound-webhooks/${id}/rotate-secret`)).data;
  },
  async deleteWebhook(id: string) {
    await api.delete(`${BASE}/outbound-webhooks/${id}`);
  },
  async packages() {
    return (await api.get<ApiPackage[]>(`${BASE}/api-keys/packages`)).data;
  },
  async listKeys() {
    return (await api.get<ApiKey[]>(`${BASE}/api-keys`)).data;
  },
  async createKey(name: string, packages: string[]) {
    return (await api.post<ApiKey>(`${BASE}/api-keys`, { name, packages })).data;
  },
  async revokeKey(id: string) {
    await api.delete(`${BASE}/api-keys/${id}`);
  },
  async mcp() {
    return (await api.get<McpSettings>(`${BASE}/mcp-settings`)).data;
  },
  async saveMcp(enabled: boolean, enabledTools: string[]) {
    return (await api.put<McpSettings>(`${BASE}/mcp-settings`, { enabled, enabledTools })).data;
  },
};

/** Endereço público da API (para chaves dx_live_). */
export function apiBaseUrl() {
  const base = (api.defaults.baseURL ?? "/api/v1").replace(/\/$/, "");
  if (/^https?:\/\//.test(base)) return base;
  return typeof window === "undefined" ? base : `${window.location.origin}${base}`;
}

/** Endereço do servidor MCP: NEXT_PUBLIC_MCP_URL ou o próprio domínio + /mcp. */
export function mcpUrl() {
  const configured = process.env.NEXT_PUBLIC_MCP_URL;
  if (configured) return configured;
  return typeof window === "undefined" ? "/mcp" : `${window.location.origin}/mcp`;
}
