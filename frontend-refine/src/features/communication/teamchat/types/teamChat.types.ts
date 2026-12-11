import type { PresenceState } from "@/features/communication/omnichannel/types/omnichannel.types";

export type TeamPerson = { id: string; name: string; presence: PresenceState };

export type TeamChat = {
  id: string;
  kind: "DIRECT" | "GROUP";
  /** Na conversa direta, o nome da outra pessoa. */
  name: string;
  members: TeamPerson[];
  canRemove: boolean;
  lastMessage: string | null;
  lastAuthorName: string | null;
  lastMessageAt: string | null;
  unread: number;
};

export type TeamMessage = {
  id: string;
  /** Ordena as mensagens e marca até onde foi lido. */
  seq: number;
  authorId: string | null;
  authorName: string;
  body: string;
  createdAt: string;
};

export type CreateTeamChatRequest = {
  kind: TeamChat["kind"];
  name?: string;
  userIds: string[];
};

export type TeamChatFilter = "ALL" | "UNREAD" | "GROUPS";
