import api from "@/lib/api";
import type {
  AgentChannel,
  AgentProfile,
  AgentStatus,
  AgentVersion,
  AgentIntent,
  AppCategory,
  KnowledgeTopic,
  Readiness,
  SandboxMessage,
  FaqSuggestion,
  FaqSuggestions,
  SandboxReply,
  SenderAgentFile,
  ShadowLog,
  SuiteConversation,
  SuiteRunResult,
  AgentProfileRequest,
  AgentsOverview,
  AgentTemplate,
  KnowledgeDocument,
  KnowledgeDocumentRequest,
  UnansweredQuestion,
  UnansweredStatus,
} from "../types/agents.types";

/** Agentes de IA por empresa, IAs prontas e base de conhecimento (/api/v1/ai/...). */
export const AgentsService = {
  async overview(): Promise<AgentsOverview> {
    return (await api.get<AgentsOverview>("/ai/agent-profiles")).data;
  },
  async create(request: AgentProfileRequest): Promise<AgentProfile> {
    return (await api.post<AgentProfile>("/ai/agent-profiles", request)).data;
  },
  async update(id: string, request: AgentProfileRequest): Promise<AgentProfile> {
    return (await api.put<AgentProfile>(`/ai/agent-profiles/${id}`, request)).data;
  },
  async setActive(id: string, active: boolean): Promise<AgentProfile> {
    return (await api.post<AgentProfile>(`/ai/agent-profiles/${id}/active`, { active })).data;
  },
  async makeDefault(id: string): Promise<AgentProfile> {
    return (await api.post<AgentProfile>(`/ai/agent-profiles/${id}/default`)).data;
  },
  async remove(id: string): Promise<void> {
    await api.delete(`/ai/agent-profiles/${id}`);
  },
  async fromTemplate(code: string): Promise<AgentProfile> {
    return (await api.post<AgentProfile>(`/ai/agent-profiles/from-template/${code}`)).data;
  },
  async get(id: string): Promise<AgentProfile> {
    return (await api.get<AgentProfile>(`/ai/agent-profiles/${id}`)).data;
  },
  async setStatus(id: string, status: AgentStatus): Promise<AgentProfile> {
    return (await api.patch<AgentProfile>(`/ai/agent-profiles/${id}/status`, { status })).data;
  },
  async readiness(id: string): Promise<Readiness> {
    return (await api.get<Readiness>(`/ai/agent-profiles/${id}/readiness`)).data;
  },
  async duplicate(id: string): Promise<AgentProfile> {
    return (await api.post<AgentProfile>(`/ai/agent-profiles/${id}/duplicate`)).data;
  },
  async versions(id: string): Promise<AgentVersion[]> {
    return (await api.get<AgentVersion[]>(`/ai/agent-profiles/${id}/versions`)).data;
  },
  async restoreVersion(id: string, versionId: string): Promise<AgentProfile> {
    return (await api.post<AgentProfile>(`/ai/agent-profiles/${id}/versions/${versionId}/restore`))
      .data;
  },
  async proposeIntents(id: string, description: string): Promise<{ intents: AgentIntent[] }> {
    return (
      await api.post<{ intents: AgentIntent[] }>(`/ai/agent-profiles/${id}/intents/propose`, {
        description,
      })
    ).data;
  },
  async sandbox(id: string, messages: SandboxMessage[]): Promise<SandboxReply> {
    return (await api.post<SandboxReply>(`/ai/agent-profiles/${id}/sandbox`, { messages })).data;
  },
  async suite(id: string): Promise<SuiteConversation[]> {
    return (await api.get<SuiteConversation[]>(`/ai/agent-profiles/${id}/test-suite`)).data;
  },
  async suiteCandidates(): Promise<SuiteConversation[]> {
    return (await api.get<SuiteConversation[]>("/ai/agent-profiles/test-suite/candidates")).data;
  },
  async addToSuite(id: string, conversationIds: string[]): Promise<SuiteConversation[]> {
    return (
      await api.post<SuiteConversation[]>(`/ai/agent-profiles/${id}/test-suite`, {
        conversationIds,
      })
    ).data;
  },
  async removeFromSuite(id: string, conversationId: string): Promise<void> {
    await api.delete(`/ai/agent-profiles/${id}/test-suite/${conversationId}`);
  },
  async runSuite(id: string): Promise<SuiteRunResult> {
    return (await api.post<SuiteRunResult>(`/ai/agent-profiles/${id}/test-suite/run`)).data;
  },
  async shadowLogs(id: string): Promise<ShadowLog[]> {
    return (await api.get<ShadowLog[]>(`/ai/agent-profiles/${id}/shadow-logs`)).data;
  },
  async agentQuestions(id: string): Promise<UnansweredQuestion[]> {
    return (await api.get<UnansweredQuestion[]>(`/ai/agent-profiles/${id}/unanswered-questions`))
      .data;
  },
  async appCategories(): Promise<AppCategory[]> {
    return (await api.get<AppCategory[]>("/ai/app-categories")).data;
  },
  async topics(agentProfileId?: string): Promise<KnowledgeTopic[]> {
    return (
      await api.get<KnowledgeTopic[]>("/ai/knowledge/topics", {
        params: agentProfileId ? { agentProfileId } : undefined,
      })
    ).data;
  },
  async addTopic(name: string, agentProfileId?: string | null): Promise<KnowledgeTopic> {
    return (await api.post<KnowledgeTopic>("/ai/knowledge/topics", { name, agentProfileId })).data;
  },
  async removeTopic(id: string): Promise<void> {
    await api.delete(`/ai/knowledge/topics/${id}`);
  },
  async uploadKnowledge(file: File, agentProfileId?: string | null): Promise<KnowledgeDocument> {
    const form = new FormData();
    form.append("file", file);
    return (
      await api.post<KnowledgeDocument>("/ai/knowledge/upload", form, {
        params: agentProfileId ? { agentProfileId } : undefined,
        headers: { "Content-Type": "multipart/form-data" },
      })
    ).data;
  },
  async addSource(
    kind: "site" | "youtube",
    url: string,
    agentProfileId?: string | null,
  ): Promise<KnowledgeDocument> {
    return (await api.post<KnowledgeDocument>(`/ai/knowledge/${kind}`, { url, agentProfileId }))
      .data;
  },
  async exportJson(id: string): Promise<SenderAgentFile> {
    return (await api.get<SenderAgentFile>(`/ai/agent-profiles/${id}/export`)).data;
  },
  async importJson(data: SenderAgentFile): Promise<AgentProfile> {
    return (await api.post<AgentProfile>("/ai/agent-profiles/import", data)).data;
  },
  async linkChannel(channelId: string, agentProfileId: string | null): Promise<AgentChannel[]> {
    return (
      await api.put<AgentChannel[]>(`/ai/agent-profiles/channels/${channelId}`, { agentProfileId })
    ).data;
  },
  async templates(): Promise<AgentTemplate[]> {
    return (await api.get<AgentTemplate[]>("/ai/templates")).data;
  },
  async suggestFaqs(documentId: string): Promise<FaqSuggestions> {
    return (await api.post<FaqSuggestions>(`/ai/knowledge/${documentId}/faq-suggestions`)).data;
  },
  async saveFaqs(documentId: string, items: FaqSuggestion[]): Promise<KnowledgeDocument[]> {
    return (await api.post<KnowledgeDocument[]>(`/ai/knowledge/${documentId}/faqs`, { items }))
      .data;
  },
  async knowledge(): Promise<KnowledgeDocument[]> {
    return (await api.get<KnowledgeDocument[]>("/ai/knowledge")).data;
  },
  async createKnowledge(request: KnowledgeDocumentRequest): Promise<KnowledgeDocument> {
    return (await api.post<KnowledgeDocument>("/ai/knowledge", request)).data;
  },
  async updateKnowledge(id: string, request: KnowledgeDocumentRequest): Promise<KnowledgeDocument> {
    return (await api.put<KnowledgeDocument>(`/ai/knowledge/${id}`, request)).data;
  },
  async removeKnowledge(id: string): Promise<void> {
    await api.delete(`/ai/knowledge/${id}`);
  },
  async questions(status?: UnansweredStatus): Promise<UnansweredQuestion[]> {
    return (
      await api.get<UnansweredQuestion[]>("/ai/unanswered-questions", {
        params: status ? { status } : undefined,
      })
    ).data;
  },
  async answerQuestion(id: string, answer: string): Promise<UnansweredQuestion> {
    return (await api.post<UnansweredQuestion>(`/ai/unanswered-questions/${id}/answer`, { answer }))
      .data;
  },
  async ignoreQuestion(id: string): Promise<UnansweredQuestion> {
    return (await api.post<UnansweredQuestion>(`/ai/unanswered-questions/${id}/ignore`)).data;
  },
};

/** Mensagem amigável a partir do erro da API (campo "message" do backend). */
export function agentsErrorMessage(error: unknown): string {
  const status = (error as { response?: { status?: number } })?.response?.status;
  if (status === 404) return "Recurso indisponível no servidor.";
  const data = (error as { response?: { data?: { message?: string } } })?.response?.data;
  return data?.message ?? "Não foi possível concluir. Tente de novo.";
}

/** Baixa o agente no formato sender.agent v1. */
export async function downloadAgentJson(agent: { id: string; name: string }): Promise<void> {
  const data = await AgentsService.exportJson(agent.id);
  const blob = new Blob([JSON.stringify(data, null, 2)], { type: "application/json" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `${agent.name.toLowerCase().replace(/[^a-z0-9]+/g, "-") || "agente"}.agent.json`;
  a.click();
  URL.revokeObjectURL(url);
}
