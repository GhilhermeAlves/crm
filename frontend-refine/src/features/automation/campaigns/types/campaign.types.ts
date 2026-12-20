export const CAMPAIGN_STATUSES = [
  "DRAFT",
  "SCHEDULED",
  "RUNNING",
  "PAUSED",
  "COMPLETED",
  "CANCELLED",
] as const;
export type CampaignStatus = (typeof CAMPAIGN_STATUSES)[number];

export const AUDIENCE_TYPES = ["CONTACTS", "LEADS", "SELECTED"] as const;
export type AudienceType = (typeof AUDIENCE_TYPES)[number];

export const AUDIENCE_SHORT_LABEL: Record<AudienceType, string> = {
  CONTACTS: "Contatos",
  LEADS: "Leads",
  SELECTED: "Contatos selecionados",
};

/** Edição permitida enquanto a campanha não começou a enviar. */
export const isCampaignEditable = (status: CampaignStatus) =>
  status === "DRAFT" || status === "SCHEDULED";

export const CHANNEL_TYPES = ["WHATSAPP", "EMAIL"] as const;
export type ChannelType = (typeof CHANNEL_TYPES)[number];

export type CampaignChannelInfo = {
  id: string;
  channelType: string;
  providerChannelId: string;
  templateId: string;
  templateVersion: number;
};

export type Campaign = {
  id: string;
  companyId: string;
  name: string;
  description: string | null;
  status: CampaignStatus;
  audienceType: AudienceType;
  audienceCriteria: string | null;
  estimatedRecipients: number;
  scheduledAt: string | null;
  timezone: string;
  startedAt: string | null;
  completedAt: string | null;
  createdBy: string | null;
  costCents: number;
  channelId: string | null;
  channelType: string | null;
  providerChannelId: string | null;
  templateId: string | null;
  templateVersion: number | null;
  /** Campanha por e-mail: agente que escreve, objetivo e quando as amostras foram vistas. */
  agentProfileId: string | null;
  objective: string | null;
  previewedAt: string | null;
  createdAt: string;
  updatedAt: string;
};

export type CampaignMetrics = {
  campaigns: number;
  sentMessages: number;
  deliveryRatePercent: number | null;
  totalCostCents: number;
};

export type MessageTemplate = {
  id: string;
  companyId: string;
  name: string;
  channelType: string;
  subject: string | null;
  body: string;
  variables: string[];
  status: "ACTIVE" | "ARCHIVED";
  version: number;
  externalTemplateId: string | null;
  createdAt: string;
  updatedAt: string;
};

export type CampaignExecution = {
  id: string;
  campaignId: string;
  status: "RUNNING" | "PAUSED" | "COMPLETED" | "CANCELLED";
  totalRecipients: number;
  processedCount: number;
  failedCount: number;
  startedAt: string | null;
  finishedAt: string | null;
};

export type { PageResponse } from "@/types/page";

export type ListCampaignsParams = {
  page?: number;
  pageSize?: number;
  status?: CampaignStatus;
  audienceType?: AudienceType;
  name?: string;
};

export type CreateCampaignRequest = {
  name: string;
  description?: string;
  audienceType: AudienceType;
  audienceCriteria?: string;
  timezone?: string;
};

export type UpdateCampaignRequest = {
  name?: string;
  description?: string;
  /** Troca o público; SELECTED leva audienceCriteria = {"contactIds": [...]}. */
  audienceType?: AudienceType;
  audienceCriteria?: string;
};

export type AttachChannelRequest = {
  channelType: string;
  /** WhatsApp: canal do omnichannel. E-mail não usa (sai pela conta da empresa). */
  providerChannelId?: string;
  templateId?: string;
  agentProfileId?: string;
  objective?: string;
};

export type ScheduleCampaignRequest = {
  scheduledAt: string;
};
