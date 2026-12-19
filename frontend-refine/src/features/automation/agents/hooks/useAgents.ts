import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { AgentsService, agentsErrorMessage } from "../services/agents.service";
import type {
  AgentStatus,
  SenderAgentFile,
  AgentProfileRequest,
  FaqSuggestion,
  KnowledgeDocumentRequest,
  UnansweredStatus,
} from "../types/agents.types";

const KEYS = {
  overview: ["ai", "agent-profiles"] as const,
  templates: ["ai", "templates"] as const,
  knowledge: ["ai", "knowledge"] as const,
  questions: (status?: UnansweredStatus) => ["ai", "unanswered", status ?? "ALL"] as const,
  agent: (id: string) => ["ai", "agent-profiles", id] as const,
};

export const AGENT_KEYS = KEYS;

export function useAgentsOverview(enabled = true) {
  return useQuery({ queryKey: KEYS.overview, queryFn: () => AgentsService.overview(), enabled });
}

export function useAgentTemplates(enabled = true) {
  return useQuery({
    queryKey: KEYS.templates,
    queryFn: () => AgentsService.templates(),
    enabled,
  });
}

export function useKnowledgeDocuments() {
  return useQuery({ queryKey: KEYS.knowledge, queryFn: () => AgentsService.knowledge() });
}

export function useUnansweredQuestions(status?: UnansweredStatus) {
  return useQuery({
    queryKey: KEYS.questions(status),
    queryFn: () => AgentsService.questions(status),
  });
}

/** Mutação que avisa o erro e recarrega os agentes (e o que mais for passado). */
function useAgentMutation<TArgs, TResult>(
  fn: (args: TArgs) => Promise<TResult>,
  success: string,
  extraKeys: readonly (readonly string[])[] = [],
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: fn,
    onError: (error: unknown) => {
      toast.error(agentsErrorMessage(error));
    },
    onSuccess: () => {
      // "ai/agent-profiles" cobre a lista e cada agente aberto.
      queryClient.invalidateQueries({ queryKey: KEYS.overview });
      extraKeys.forEach((key) => queryClient.invalidateQueries({ queryKey: key }));
      if (success) toast.success(success);
    },
  });
}

export function useCreateAgent() {
  return useAgentMutation((r: AgentProfileRequest) => AgentsService.create(r), "Agente criado.");
}

export function useUpdateAgent() {
  return useAgentMutation(
    ({ id, request }: { id: string; request: AgentProfileRequest }) =>
      AgentsService.update(id, request),
    "Agente salvo.",
  );
}

export function useSetAgentActive() {
  return useAgentMutation(
    ({ id, active }: { id: string; active: boolean }) => AgentsService.setActive(id, active),
    "",
  );
}

export function useMakeDefaultAgent() {
  return useAgentMutation((id: string) => AgentsService.makeDefault(id), "Agente padrão definido.");
}

export function useDeleteAgent() {
  return useAgentMutation((id: string) => AgentsService.remove(id), "Agente excluído.");
}

export function useAgentFromTemplate() {
  return useAgentMutation(
    (code: string) => AgentsService.fromTemplate(code),
    "IA pronta adicionada aos seus agentes.",
  );
}

export function useImportAgent() {
  return useAgentMutation(
    (data: SenderAgentFile) => AgentsService.importJson(data),
    "Agente importado.",
  );
}

export function useLinkChannel() {
  return useAgentMutation(
    ({ channelId, agentProfileId }: { channelId: string; agentProfileId: string | null }) =>
      AgentsService.linkChannel(channelId, agentProfileId),
    "Número atualizado.",
    [KEYS.templates],
  );
}

export function useSaveKnowledge() {
  return useAgentMutation(
    ({ id, request }: { id?: string; request: KnowledgeDocumentRequest }) =>
      id ? AgentsService.updateKnowledge(id, request) : AgentsService.createKnowledge(request),
    "Conhecimento salvo.",
    [KEYS.knowledge, KEYS.templates],
  );
}

/** Pede à IA perguntas e respostas a partir do documento (não grava; gasta créditos de IA). */
export function useSuggestFaqs() {
  return useMutation({
    mutationFn: (documentId: string) => AgentsService.suggestFaqs(documentId),
    onError: (e: unknown) => {
      toast.error(agentsErrorMessage(e));
    },
  });
}

export function useSaveFaqs() {
  return useAgentMutation(
    ({ documentId, items }: { documentId: string; items: FaqSuggestion[] }) =>
      AgentsService.saveFaqs(documentId, items),
    "Perguntas salvas na base de conhecimento.",
    [KEYS.knowledge, KEYS.templates],
  );
}

export function useDeleteKnowledge() {
  return useAgentMutation(
    (id: string) => AgentsService.removeKnowledge(id),
    "Conhecimento removido.",
    [KEYS.knowledge, KEYS.templates],
  );
}

export function useAnswerQuestion() {
  return useAgentMutation(
    ({ id, answer }: { id: string; answer: string }) => AgentsService.answerQuestion(id, answer),
    "Resposta salva na base de conhecimento.",
    [["ai", "unanswered"], KEYS.knowledge],
  );
}

export function useIgnoreQuestion() {
  return useAgentMutation((id: string) => AgentsService.ignoreQuestion(id), "Pergunta arquivada.", [
    ["ai", "unanswered"],
  ]);
}

// ---------------------------------------------------------------- Fase 3.1

export function useAgent(id: string) {
  return useQuery({ queryKey: KEYS.agent(id), queryFn: () => AgentsService.get(id) });
}

export function useAgentReadiness(id: string | null, enabled = true) {
  return useQuery({
    queryKey: ["ai", "agent-profiles", id ?? "-", "readiness"],
    queryFn: () => AgentsService.readiness(id as string),
    enabled: !!id && enabled,
  });
}

export function useAgentVersions(id: string) {
  return useQuery({
    queryKey: ["ai", "agent-profiles", id, "versions"],
    queryFn: () => AgentsService.versions(id),
  });
}

export function useAgentSuite(id: string) {
  return useQuery({
    queryKey: ["ai", "agent-profiles", id, "suite"],
    queryFn: () => AgentsService.suite(id),
  });
}

export function useSuiteCandidates(enabled: boolean) {
  return useQuery({
    queryKey: ["ai", "suite-candidates"],
    queryFn: () => AgentsService.suiteCandidates(),
    enabled,
  });
}

export function useShadowLogs(id: string, enabled: boolean) {
  return useQuery({
    queryKey: ["ai", "agent-profiles", id, "shadow"],
    queryFn: () => AgentsService.shadowLogs(id),
    enabled,
  });
}

export function useAgentQuestions(id: string) {
  return useQuery({
    queryKey: ["ai", "unanswered", "agent", id],
    queryFn: () => AgentsService.agentQuestions(id),
  });
}

export function useAppCategories() {
  return useQuery({
    queryKey: ["ai", "app-categories"],
    queryFn: () => AgentsService.appCategories(),
    staleTime: Infinity,
  });
}

export function useKnowledgeTopics(agentProfileId?: string) {
  return useQuery({
    queryKey: ["ai", "knowledge-topics", agentProfileId ?? "ALL"],
    queryFn: () => AgentsService.topics(agentProfileId),
  });
}

export function useSetAgentStatus() {
  return useAgentMutation(
    ({ id, status }: { id: string; status: AgentStatus }) => AgentsService.setStatus(id, status),
    "Status atualizado.",
  );
}

export function useDuplicateAgent() {
  return useAgentMutation((id: string) => AgentsService.duplicate(id), "Agente duplicado.");
}

export function useRestoreVersion() {
  return useAgentMutation(
    ({ id, versionId }: { id: string; versionId: string }) =>
      AgentsService.restoreVersion(id, versionId),
    "Versão restaurada.",
  );
}

export function useProposeIntents() {
  return useMutation({
    mutationFn: ({ id, description }: { id: string; description: string }) =>
      AgentsService.proposeIntents(id, description),
    onError: (error: unknown) => {
      toast.error(agentsErrorMessage(error));
    },
  });
}

export function useAddToSuite() {
  return useAgentMutation(
    ({ id, conversationIds }: { id: string; conversationIds: string[] }) =>
      AgentsService.addToSuite(id, conversationIds),
    "Conversas adicionadas ao conjunto.",
  );
}

export function useRemoveFromSuite() {
  return useAgentMutation(
    ({ id, conversationId }: { id: string; conversationId: string }) =>
      AgentsService.removeFromSuite(id, conversationId),
    "",
  );
}

export function useRunSuite() {
  return useAgentMutation((id: string) => AgentsService.runSuite(id), "Conjunto de teste rodado.");
}

export function useAddTopic() {
  return useAgentMutation(
    ({ name, agentProfileId }: { name: string; agentProfileId?: string | null }) =>
      AgentsService.addTopic(name, agentProfileId),
    "Assunto criado.",
    [["ai", "knowledge-topics"]],
  );
}

export function useRemoveTopic() {
  return useAgentMutation((id: string) => AgentsService.removeTopic(id), "Assunto removido.", [
    ["ai", "knowledge-topics"],
  ]);
}

export function useUploadKnowledge() {
  return useAgentMutation(
    ({ file, agentProfileId }: { file: File; agentProfileId?: string | null }) =>
      AgentsService.uploadKnowledge(file, agentProfileId),
    "Arquivo adicionado à base.",
    [KEYS.knowledge],
  );
}

export function useAddKnowledgeSource() {
  return useAgentMutation(
    ({
      kind,
      url,
      agentProfileId,
    }: {
      kind: "site" | "youtube";
      url: string;
      agentProfileId?: string | null;
    }) => AgentsService.addSource(kind, url, agentProfileId),
    "Fonte registrada. Ela entra na base quando o conteúdo for processado.",
    [KEYS.knowledge],
  );
}
