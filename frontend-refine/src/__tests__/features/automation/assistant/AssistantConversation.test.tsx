import { beforeEach, describe, expect, it, vi } from "vitest";
import { act, fireEvent, render, screen } from "@testing-library/react";
import { AssistantConversation } from "@/features/automation/assistant/components/AssistantConversation";
import { useAssistantShell } from "@/features/automation/assistant/components/AssistantShell";

const { chatMock, feedbackMock, messagesQuery, state } = vi.hoisted(() => ({
  chatMock: vi.fn(),
  feedbackMock: vi.fn(),
  messagesQuery: vi.fn(),
  state: { resetKey: 0, setLastConversation: vi.fn() },
}));

vi.mock("next/navigation", () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock("@tanstack/react-query", () => ({
  useQueryClient: () => ({ invalidateQueries: vi.fn() }),
}));
vi.mock("@/features/identity/auth/hooks/useAuth", () => ({
  useAuth: () => ({ user: { id: "u-1", companyId: "c-1" } }),
}));
vi.mock("@/features/automation/ai/hooks/useAi", () => ({
  useAiPermissions: () => ({ canChat: true }),
  useAiChat: () => ({ mutate: chatMock, isPending: false }),
  useAiConversations: () => ({ data: [], isLoading: false }),
  useAiConversationMessages: (id: string | null) => messagesQuery(id),
  useAiConversationActions: () => ({ data: [] }),
  useGenerateDailyReport: () => ({ mutate: vi.fn(), isPending: false }),
}));
vi.mock("@/features/automation/ai/hooks/useAiContext", () => ({
  useAiContext: () => null,
  useAiScreenContext: () => null,
}));
vi.mock("@/features/automation/ai/services/ai.service", () => ({
  aiErrorMessage: () => "Tente novamente.",
}));
vi.mock("@/features/automation/assistant/hooks/useAssistant", () => ({
  useMessageFeedback: () => ({ mutate: feedbackMock, isPending: false }),
}));
vi.mock("@/features/automation/assistant/components/AssistantShell", () => ({
  useAssistantShell: vi.fn(),
}));

const reply = {
  id: "m-2",
  conversationId: "conv-1",
  role: "assistant" as const,
  content: "Bruno tem 4 tarefas atrasadas.",
  createdAt: "2026-12-16T10:00:00",
  costBrl: 0.0787,
  sources: ["TASK_COUNT", "WAITING"],
  feedback: null,
};

beforeEach(() => {
  chatMock.mockReset();
  feedbackMock.mockReset();
  state.resetKey = 0;
  state.setLastConversation.mockReset();
  vi.mocked(useAssistantShell).mockImplementation(() => ({ ...state }));
  messagesQuery.mockReturnValue({ data: undefined, isFetching: false, isError: false });
  window.history.replaceState(null, "", "/assistente");
});

describe("AssistantConversation", () => {
  it("mostra as três sugestões e envia a escolhida", () => {
    render(<AssistantConversation />);
    const suggestions = screen.getByLabelText("Continue perguntando");
    expect(suggestions.querySelectorAll("button")).toHaveLength(3);

    fireEvent.click(screen.getByText("Quais negócios estão parados no pipeline?"));
    expect(chatMock.mock.calls[0][0]).toEqual({
      message: "Quais negócios estão parados no pipeline?",
      conversationId: null,
      context: null,
    });
    expect(screen.queryByLabelText("Continue perguntando")).toBeNull();
  });

  it("depois da resposta mostra custo, regras e atalhos, e troca o endereço", () => {
    render(<AssistantConversation />);
    fireEvent.change(screen.getByLabelText("Mensagem para o assistente"), {
      target: { value: "Quem está atrasado?" },
    });
    fireEvent.click(screen.getByLabelText("Enviar mensagem"));
    act(() =>
      chatMock.mock.calls[0][1].onSuccess({
        conversationId: "conv-1",
        message: reply.content,
        provider: "FAKE",
        reply,
      }),
    );

    expect(screen.getByText("R$ 0,0787 do crédito de IA")).toBeTruthy();
    expect(screen.getByText("Como contamos")).toBeTruthy();
    expect(screen.getByRole("link", { name: "Abrir tarefas" }).getAttribute("href")).toBe("/tasks");
    expect(screen.getByRole("link", { name: "Abrir conversas" }).getAttribute("href")).toBe(
      "/inbox",
    );
    expect(window.location.pathname).toBe("/assistente/conv-1");
    expect(state.setLastConversation).toHaveBeenCalledWith("conv-1");
  });

  it("abre a conversa do endereço e avalia a resposta", () => {
    messagesQuery.mockReturnValue({ data: [reply], isFetching: false, isError: false });
    render(<AssistantConversation conversationId="conv-1" />);
    expect(screen.getByText(reply.content)).toBeTruthy();

    fireEvent.click(screen.getByLabelText("Não gostei da resposta"));
    expect(feedbackMock).toHaveBeenCalledWith({ id: "m-2", value: "DISLIKE" }, expect.any(Object));
  });

  it("espera a busca terminar antes de usar o histórico em cache", () => {
    messagesQuery.mockReturnValue({ data: [], isFetching: true, isError: false });
    const { rerender } = render(<AssistantConversation conversationId="conv-1" />);
    expect(screen.getByText("Carregando conversa...")).toBeTruthy();

    messagesQuery.mockReturnValue({ data: [reply], isFetching: false, isError: false });
    rerender(<AssistantConversation conversationId="conv-1" />);
    expect(screen.getByText(reply.content)).toBeTruthy();
  });

  it("pergunta pronta vem escrita, sem enviar; nova conversa limpa o campo", () => {
    const { rerender } = render(<AssistantConversation question="Quem espera?" />);
    const field = () => screen.getByLabelText("Mensagem para o assistente") as HTMLTextAreaElement;
    expect(field().value).toBe("Quem espera?");
    expect(chatMock).not.toHaveBeenCalled();

    state.resetKey = 1;
    rerender(<AssistantConversation />);
    expect(field().value).toBe("");
  });

  it("sem ditado no navegador o microfone fica desligado", () => {
    render(<AssistantConversation />);
    const mic = screen.getByLabelText("Falar em vez de digitar") as HTMLButtonElement;
    expect(mic.disabled).toBe(true);
  });
});
