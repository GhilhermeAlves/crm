import { normalizePage } from "@/types/page";
import api from "@/lib/api";
import type {
  ApprovedTemplate,
  RealtimeTicket,
  Channel,
  StartConversationRequest,
  TemplateChoice,
  TemplateSyncStatus,
  ChannelRequest,
  Conversation,
  BulkRequest,
  BulkResult,
  CloseReason,
  SlaPolicy,
  ScheduledMessage,
  ScheduleMessageRequest,
  ConversationAction,
  MonitorArrival,
  MonitorBoard,
  MonitorSummary,
  ConversationNote,
  ConversationDetail,
  ConversationEvent,
  InboxAgent,
  InboxMessageHit,
  MessageSearchParams,
  QuickReply,
  QuickReplyRequest,
  ResolveRequest,
  Ticket,
  InboxFilter,
  InboxListResponse,
  InboxQueue,
  FollowUp,
  FollowUpRequest,
  IgnoredContact,
  IgnoredContactRequest,
  Message,
  MessageSearchResult,
  Page,
} from "../types/omnichannel.types";

const BASE = "/omnichannel";

export const OmnichannelService = {
  // Canais
  async listChannels(): Promise<Channel[]> {
    const response = await api.get<Channel[]>(`${BASE}/channels`);
    return response.data;
  },

  async createChannel(data: ChannelRequest): Promise<Channel> {
    const response = await api.post<Channel>(`${BASE}/channels`, data);
    return response.data;
  },

  async updateChannel(id: string, data: ChannelRequest): Promise<Channel> {
    const response = await api.put<Channel>(`${BASE}/channels/${id}`, data);
    return response.data;
  },

  async setChannelStatus(id: string, status: Channel["status"]): Promise<Channel> {
    const response = await api.patch<Channel>(`${BASE}/channels/${id}/status`, {
      status,
    });
    return response.data;
  },

  async deleteChannel(id: string): Promise<void> {
    await api.delete(`${BASE}/channels/${id}`);
  },

  // Painel ao vivo
  async monitorSummary(): Promise<MonitorSummary> {
    const response = await api.get<MonitorSummary>(`${BASE}/monitor/summary`);
    return response.data;
  },

  async monitorBoard(): Promise<MonitorBoard> {
    const response = await api.get<MonitorBoard>(`${BASE}/monitor/board`);
    return response.data;
  },

  async monitorArrivals(): Promise<MonitorArrival[]> {
    const response = await api.get<MonitorArrival[]>(`${BASE}/monitor/arrivals`);
    return response.data;
  },

  /** Sem `paused`, só avisa que a tela está aberta. */
  async presence(paused?: boolean): Promise<{ paused: boolean }> {
    const response = await api.put<{ paused: boolean }>(`${BASE}/presence`, { paused });
    return response.data;
  },

  // Inbox
  async listConversations(
    filter: InboxFilter = {},
    page = 0,
    pageSize = 50,
  ): Promise<InboxListResponse> {
    const params: Record<string, string | number | boolean> = { page, pageSize };
    if (filter.tab) params.tab = filter.tab;
    if (filter.q?.trim()) params.q = filter.q.trim();
    if (filter.channelId) params.channelId = filter.channelId;
    if (filter.channelType) params.channelType = filter.channelType;
    if (filter.queueId) params.queueId = filter.queueId;
    if (filter.sort) params.sort = filter.sort;
    if (filter.assigneeId) params.assigneeId = filter.assigneeId;
    if (filter.group !== undefined) params.group = filter.group;
    if (filter.unreadOnly) params.unreadOnly = true;
    if (filter.window) params.window = filter.window;
    if (filter.tagId) params.tagId = filter.tagId;
    if (filter.lastFrom) params.lastFrom = filter.lastFrom;
    if (filter.lastTo) params.lastTo = filter.lastTo;
    const response = await api.get<InboxListResponse>(`${BASE}/inbox`, { params });
    return response.data;
  },

  async searchAllMessages(
    params: MessageSearchParams,
    page = 0,
    pageSize = 30,
  ): Promise<Page<InboxMessageHit>> {
    const response = await api.get<Page<InboxMessageHit>>(`${BASE}/inbox/messages/search`, {
      params: { ...params, page, pageSize },
    });
    return normalizePage(response.data);
  },

  async runBulk(request: BulkRequest): Promise<BulkResult> {
    const response = await api.post<BulkResult>(`${BASE}/inbox/bulk`, request);
    return response.data;
  },

  async getConversation(
    conversationId: string,
    page = 0,
    pageSize = 30,
  ): Promise<ConversationDetail> {
    const response = await api.get<ConversationDetail>(`${BASE}/inbox/${conversationId}`, {
      params: { page, pageSize },
    });
    return { ...response.data, messages: normalizePage(response.data.messages) };
  },

  async searchMessages(conversationId: string, q: string): Promise<MessageSearchResult[]> {
    const response = await api.get<MessageSearchResult[]>(
      `${BASE}/inbox/${conversationId}/messages/search`,
      { params: { q } },
    );
    return response.data;
  },

  async startConversation(request: StartConversationRequest): Promise<{ conversationId: string }> {
    const response = await api.post<{ conversationId: string }>(`${BASE}/inbox`, request);
    return response.data;
  },

  async sendTemplate(conversationId: string, choice: TemplateChoice): Promise<void> {
    await api.post(`${BASE}/inbox/${conversationId}/messages/template`, choice);
  },

  async listTemplates(companyId: string, channelId: string): Promise<ApprovedTemplate[]> {
    const response = await api.get<ApprovedTemplate[]>(
      `/companies/${companyId}/templates/approved`,
      { params: { channelId } },
    );
    return response.data;
  },

  async templateSync(companyId: string, channelId: string): Promise<TemplateSyncStatus> {
    const response = await api.get<TemplateSyncStatus>(`/companies/${companyId}/templates/sync`, {
      params: { channelId },
    });
    return response.data;
  },

  async requestTemplateSync(companyId: string, channelId: string): Promise<TemplateSyncStatus> {
    const response = await api.post<TemplateSyncStatus>(
      `/companies/${companyId}/templates/sync`,
      null,
      { params: { channelId } },
    );
    return response.data;
  },

  async sendMedia(conversationId: string, file: File, caption: string): Promise<Message> {
    const form = new FormData();
    form.append("file", file);
    if (caption) form.append("caption", caption);
    const response = await api.post<Message>(
      `${BASE}/inbox/${conversationId}/messages/media`,
      form,
      // `null` deixa o navegador montar o multipart com o boundary.
      { headers: { "Content-Type": null } },
    );
    return response.data;
  },

  async getMedia(conversationId: string, messageId: string): Promise<Blob> {
    const response = await api.get<Blob>(
      `${BASE}/inbox/${conversationId}/messages/${messageId}/media`,
      { responseType: "blob" },
    );
    return response.data;
  },

  async sendMessage(conversationId: string, body: string): Promise<Message> {
    const response = await api.post<Message>(`${BASE}/inbox/${conversationId}/messages`, { body });
    return response.data;
  },

  /** Tenta de novo uma mensagem que não foi enviada. */
  async retryMessage(conversationId: string, messageId: string): Promise<Message> {
    const response = await api.post<Message>(
      `${BASE}/inbox/${conversationId}/messages/${messageId}/retry`,
    );
    return response.data;
  },

  async listAgents(): Promise<InboxAgent[]> {
    const response = await api.get<InboxAgent[]>(`${BASE}/inbox/agents`);
    return response.data;
  },

  async listEvents(conversationId: string): Promise<ConversationEvent[]> {
    const response = await api.get<ConversationEvent[]>(`${BASE}/inbox/${conversationId}/events`);
    return response.data;
  },

  /** Encaminhar, tirar responsável, voltar para Aguardando ou marcar como não lida. */
  async setPinned(conversationId: string, pinned: boolean): Promise<void> {
    const url = `${BASE}/inbox/${conversationId}/pin`;
    await (pinned ? api.put(url) : api.delete(url));
  },

  async runAction(conversationId: string, action: ConversationAction): Promise<Conversation> {
    const response = await api.post<Conversation>(
      `${BASE}/inbox/${conversationId}/${action.type}`,
      action.type === "assign" ? { userId: action.userId } : undefined,
    );
    return response.data;
  },

  async markRead(conversationId: string): Promise<void> {
    await api.post(`${BASE}/inbox/${conversationId}/read`);
  },

  /** Um humano assume a conversa: IA autônoma fica suspensa (Sprint 3-B). */
  async takeover(conversationId: string): Promise<Conversation> {
    const response = await api.post<Conversation>(`${BASE}/inbox/${conversationId}/takeover`);
    return response.data;
  },

  /** Restabelece o atendimento automático (Sprint 3-B). */
  async moveToQueue(conversationId: string, queueId: string | null): Promise<Conversation> {
    const response = await api.post<Conversation>(`${BASE}/inbox/${conversationId}/queue`, {
      queueId,
    });
    return response.data;
  },

  async listQueues(): Promise<InboxQueue[]> {
    const response = await api.get<InboxQueue[]>(`${BASE}/queues`);
    return response.data;
  },

  async createQueue(name: string): Promise<InboxQueue> {
    const response = await api.post<InboxQueue>(`${BASE}/queues`, { name });
    return response.data;
  },

  async renameQueue(id: string, name: string): Promise<InboxQueue> {
    const response = await api.put<InboxQueue>(`${BASE}/queues/${id}`, { name });
    return response.data;
  },

  async deleteQueue(id: string): Promise<void> {
    await api.delete(`${BASE}/queues/${id}`);
  },

  async accept(conversationId: string): Promise<Conversation> {
    const response = await api.post<Conversation>(`${BASE}/inbox/${conversationId}/accept`);
    return response.data;
  },

  async resolve(conversationId: string, request: ResolveRequest = {}): Promise<Conversation> {
    const response = await api.post<Conversation>(
      `${BASE}/inbox/${conversationId}/resolve`,
      request,
    );
    return response.data;
  },

  async listTickets(conversationId: string): Promise<Ticket[]> {
    const response = await api.get<Ticket[]>(`${BASE}/inbox/${conversationId}/tickets`);
    return response.data;
  },

  /** Bilhete de uso único para abrir a conexão em tempo real. */
  async realtimeTicket(): Promise<RealtimeTicket> {
    const response = await api.post<RealtimeTicket>("/realtime/ticket");
    return response.data;
  },

  async listNotes(conversationId: string): Promise<ConversationNote[]> {
    const response = await api.get<ConversationNote[]>(`${BASE}/inbox/${conversationId}/notes`);
    return response.data;
  },

  async addNote(conversationId: string, body: string): Promise<ConversationNote> {
    const response = await api.post<ConversationNote>(`${BASE}/inbox/${conversationId}/notes`, {
      body,
    });
    return response.data;
  },

  async deleteNote(conversationId: string, noteId: string): Promise<void> {
    await api.delete(`${BASE}/inbox/${conversationId}/notes/${noteId}`);
  },

  async listQuickReplies(): Promise<QuickReply[]> {
    const response = await api.get<QuickReply[]>(`${BASE}/quick-replies`);
    return response.data;
  },

  /** Sem id, cria. */
  async saveQuickReply(request: QuickReplyRequest, id?: string): Promise<QuickReply> {
    const response = id
      ? await api.put<QuickReply>(`${BASE}/quick-replies/${id}`, request)
      : await api.post<QuickReply>(`${BASE}/quick-replies`, request);
    return response.data;
  },

  async deleteQuickReply(id: string): Promise<void> {
    await api.delete(`${BASE}/quick-replies/${id}`);
  },

  async listCloseReasons(): Promise<CloseReason[]> {
    const response = await api.get<CloseReason[]>(`${BASE}/close-reasons`);
    return response.data;
  },

  async createCloseReason(name: string): Promise<CloseReason> {
    const response = await api.post<CloseReason>(`${BASE}/close-reasons`, { name });
    return response.data;
  },

  async renameCloseReason(id: string, name: string): Promise<CloseReason> {
    const response = await api.put<CloseReason>(`${BASE}/close-reasons/${id}`, { name });
    return response.data;
  },

  async deleteCloseReason(id: string): Promise<void> {
    await api.delete(`${BASE}/close-reasons/${id}`);
  },

  async listScheduled(conversationId: string): Promise<ScheduledMessage[]> {
    const response = await api.get<ScheduledMessage[]>(
      `${BASE}/inbox/${conversationId}/scheduled-messages`,
    );
    return response.data;
  },

  async scheduleMessage(
    conversationId: string,
    request: ScheduleMessageRequest,
  ): Promise<ScheduledMessage> {
    const response = await api.post<ScheduledMessage>(
      `${BASE}/inbox/${conversationId}/scheduled-messages`,
      request,
    );
    return response.data;
  },

  async cancelScheduled(conversationId: string, id: string): Promise<void> {
    await api.delete(`${BASE}/inbox/${conversationId}/scheduled-messages/${id}`);
  },

  async listSlaPolicies(): Promise<SlaPolicy[]> {
    const response = await api.get<SlaPolicy[]>(`${BASE}/sla-policies`);
    return response.data;
  },

  async saveSlaPolicy(policy: SlaPolicy): Promise<SlaPolicy> {
    const response = await api.put<SlaPolicy>(`${BASE}/sla-policies`, policy);
    return response.data;
  },

  async deleteSlaPolicy(queueId: string): Promise<void> {
    await api.delete(`${BASE}/sla-policies/${queueId}`);
  },

  async snooze(conversationId: string, until: string): Promise<Conversation> {
    const response = await api.post<Conversation>(`${BASE}/inbox/${conversationId}/snooze`, {
      until,
    });
    return response.data;
  },

  async release(conversationId: string): Promise<Conversation> {
    const response = await api.post<Conversation>(`${BASE}/inbox/${conversationId}/release`);
    return response.data;
  },

  // Follow-ups --------------------------------------------------------------
  async listFollowUps(conversationId?: string, page = 0, pageSize = 20): Promise<Page<FollowUp>> {
    const response = await api.get<Page<FollowUp>>(`${BASE}/follow-ups`, {
      params: { conversationId, page, pageSize },
    });
    return normalizePage(response.data);
  },

  async createFollowUp(data: FollowUpRequest): Promise<FollowUp> {
    const response = await api.post<FollowUp>(`${BASE}/follow-ups`, data);
    return response.data;
  },

  async getFollowUp(followUpId: string): Promise<FollowUp> {
    const response = await api.get<FollowUp>(`${BASE}/follow-ups/${followUpId}`);
    return response.data;
  },

  async cancelFollowUp(followUpId: string): Promise<FollowUp> {
    const response = await api.post<FollowUp>(`${BASE}/follow-ups/${followUpId}/cancel`);
    return response.data;
  },

  // Contatos ignorados
  async listIgnoredContacts(): Promise<IgnoredContact[]> {
    const response = await api.get<IgnoredContact[]>(`${BASE}/ignored-contacts`);
    return response.data;
  },

  async addIgnoredContact(data: IgnoredContactRequest): Promise<IgnoredContact> {
    const response = await api.post<IgnoredContact>(`${BASE}/ignored-contacts`, data);
    return response.data;
  },

  async updateIgnoredContact(id: string, data: IgnoredContactRequest): Promise<IgnoredContact> {
    const response = await api.put<IgnoredContact>(`${BASE}/ignored-contacts/${id}`, data);
    return response.data;
  },

  async removeIgnoredContact(id: string): Promise<void> {
    await api.delete(`${BASE}/ignored-contacts/${id}`);
  },
};
