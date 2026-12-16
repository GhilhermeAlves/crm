export interface OutboundEvent {
  type: string;
  label: string;
}

export interface OutboundEventGroup {
  key: string;
  label: string;
  events: OutboundEvent[];
}

export type OutboundFilterKey = "pipeline_id" | "stage_id" | "tag_id" | "assignee_id";

export interface OutboundWebhook {
  id: string;
  url: string;
  channelIds: string[];
  description: string | null;
  filters: Partial<Record<OutboundFilterKey, string>>;
  events: string[];
  active: boolean;
  createdAt: string | null;
  /** Só ao criar ou gerar um novo. */
  secret: string | null;
}

export interface OutboundWebhookRequest {
  url: string;
  channelIds: string[];
  description?: string | null;
  filters: Partial<Record<OutboundFilterKey, string>>;
  events: string[];
  active?: boolean;
}

export interface ApiPackage {
  key: string;
  label: string;
  permissions: string[];
}

export interface ApiKey {
  id: string;
  name: string;
  keyPrefix: string;
  packages: string[];
  lastUsedAt: string | null;
  revokedAt: string | null;
  createdAt: string | null;
  /** Só ao criar. */
  key: string | null;
}

export interface McpTool {
  /** Identificador técnico, salvo na empresa e usado pelos assistentes. */
  name: string;
  title?: string;
  group?: string;
  description: string;
  permission: string;
}

export interface McpSettings {
  enabled: boolean;
  enabledTools: string[];
  availableTools: McpTool[];
}
