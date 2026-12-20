import api from "@/lib/api";
import type {
  CreateTeamChatRequest,
  TeamChat,
  TeamMessage,
  TeamPerson,
} from "../types/teamChat.types";

const BASE = "/team-chats";

export const TeamChatService = {
  async list(): Promise<TeamChat[]> {
    return (await api.get<TeamChat[]>(BASE)).data;
  },
  async people(): Promise<TeamPerson[]> {
    return (await api.get<TeamPerson[]>(`${BASE}/people`)).data;
  },
  async create(request: CreateTeamChatRequest): Promise<{ id: string }> {
    return (await api.post<{ id: string }>(BASE, request)).data;
  },
  async rename(chatId: string, name: string): Promise<void> {
    await api.put(`${BASE}/${chatId}`, { name });
  },
  /** Página de mensagens anteriores a `before`, em ordem de envio. */
  async messages(chatId: string, before?: number): Promise<TeamMessage[]> {
    return (await api.get<TeamMessage[]>(`${BASE}/${chatId}/messages`, { params: { before } }))
      .data;
  },
  async send(chatId: string, body: string): Promise<TeamMessage> {
    return (await api.post<TeamMessage>(`${BASE}/${chatId}/messages`, { body })).data;
  },
  async markRead(chatId: string, upTo: number): Promise<void> {
    await api.post(`${BASE}/${chatId}/read`, { upTo });
  },
  /** Apaga a conversa para todos (permissão team-chat:delete). */
  async remove(chatId: string): Promise<void> {
    await api.delete(`${BASE}/${chatId}`);
  },
  async addMembers(chatId: string, userIds: string[]): Promise<void> {
    await api.post(`${BASE}/${chatId}/members`, { userIds });
  },
  async removeMember(chatId: string, userId: string): Promise<void> {
    await api.delete(`${BASE}/${chatId}/members/${userId}`);
  },
};
