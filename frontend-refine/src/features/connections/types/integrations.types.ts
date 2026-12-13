/** Tipos da API de Integrações (Conexões › Integrações). Segredos nunca vêm da API. */

export type FieldMapping = {
  phone?: string | null;
  name?: string | null;
  variables?: Record<string, string>;
};

export type InboundWebhookStatus = "ACTIVE" | "PAUSED";

export type InboundWebhook = {
  id: string;
  name: string;
  status: InboundWebhookStatus;
  tokenPrefix: string;
  samplePayload: unknown;
  sampleReceivedAt: string | null;
  fieldMapping: FieldMapping;
  flowId: string | null;
  createdAt: string;
  /** Só na criação ou ao gerar um link novo. */
  token?: string | null;
};

export type InboundWebhookRequest = {
  name: string;
  status?: InboundWebhookStatus;
  fieldMapping?: FieldMapping;
  flowId?: string | null;
};

export type HttpMethod = "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
export type AuthType = "NONE" | "BEARER" | "BASIC" | "API_KEY";

export type AuthConfig = {
  type: AuthType;
  token?: string;
  username?: string;
  password?: string;
  headerName?: string;
  headerValue?: string;
};

export type ExternalConnection = {
  id: string;
  name: string;
  method: HttpMethod;
  url: string;
  queryParams: Record<string, string>;
  authType: AuthType | "ILEGIVEL";
  headerNames: string[];
  bodyTemplate: string | null;
  showInConversation: boolean;
  createdAt: string;
  updatedAt: string;
};

export type ConnectionRequest = {
  name: string;
  method: HttpMethod;
  url: string;
  queryParams?: Record<string, string>;
  /** Ausente mantém a autenticação atual. */
  auth?: AuthConfig;
  /** Ausente mantém os cabeçalhos atuais. */
  headers?: Record<string, string>;
  bodyTemplate?: string | null;
  showInConversation: boolean;
};

export type RunResult = {
  success: boolean;
  httpStatus: number | null;
  durationMs: number;
  body: unknown;
  error: string | null;
};

export type LogDirection = "OUTBOUND" | "INBOUND_PARTNER";

export type ExecutionLog = {
  id: string;
  direction: LogDirection;
  sourceId: string | null;
  sourceName: string | null;
  target: string | null;
  httpStatus: number | null;
  success: boolean;
  durationMs: number | null;
  error: string | null;
  payload: unknown;
  createdAt: string;
};
