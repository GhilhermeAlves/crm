export type PublicationType = "POST" | "REELS" | "STORIES";
export type PublicationStatus = "DRAFT" | "SCHEDULED" | "PUBLISHED" | "FAILED";

export interface PublicationMedia {
  id: string;
  storageObjectId: string;
  kind: "IMAGE" | "VIDEO";
  mimeType: string;
  fileName: string;
  sizeBytes: number;
  width: number | null;
  height: number | null;
  durationSeconds: number | null;
  position: number;
  url: string;
}

export interface PublicationTarget {
  id: string;
  channelId: string;
  channelType: string;
  channelProvider: string;
  channelName: string;
  externalAccountId: string | null;
  status: "PENDING" | "PUBLISHED" | "FAILED";
  externalPostId: string | null;
  errorMessage: string | null;
  publishedAt: string | null;
}

export interface Publication {
  id: string;
  companyId: string;
  title: string | null;
  caption: string | null;
  type: PublicationType;
  status: PublicationStatus;
  scheduledAt: string | null;
  timezone: string | null;
  publishedAt: string | null;
  failureReason: string | null;
  media: PublicationMedia[];
  targets: PublicationTarget[];
  createdAt: string;
  updatedAt: string;
}

export interface PublicationCounts {
  scheduled: number;
  published: number;
  failed: number;
  drafts: number;
}

export interface UpsertPublicationRequest {
  title?: string | null;
  caption?: string | null;
  type: PublicationType;
  timezone?: string | null;
  scheduledAt?: string | null;
  publishNow?: boolean;
  channelIds: string[];
  mediaIds: string[];
}
