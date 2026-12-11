import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { AiTab } from "@/features/communication/omnichannel/components/contact/AiTab";

const mutate = vi.fn();
const state = vi.hoisted(() => ({ data: undefined as unknown, isPending: false }));

vi.mock("@/features/automation/ai/hooks/useAi", () => ({
  useConversationSummary: () => ({ mutate, ...state }),
}));

describe("AiTab", () => {
  beforeEach(() => {
    mutate.mockReset();
    state.data = undefined;
    state.isPending = false;
  });

  it("pede o resumo da conversa aberta", () => {
    render(<AiTab conversationId="c1" />);
    fireEvent.click(screen.getByRole("button", { name: "Resumir conversa" }));
    expect(mutate).toHaveBeenCalledWith("c1");
  });

  it("mostra os tópicos e de quantas mensagens veio", () => {
    state.data = {
      conversationId: "c1",
      summary: "- Quer avaliação\n- Terça às 10h combinada",
      messageCount: 12,
    };
    render(<AiTab conversationId="c1" />);
    expect(screen.getAllByRole("listitem").map((li) => li.textContent)).toEqual([
      "Quer avaliação",
      "Terça às 10h combinada",
    ]);
    expect(screen.getByText(/12 mensagens/)).toBeTruthy();
    expect(screen.getByRole("button", { name: "Resumir de novo" })).toBeTruthy();
  });

  it("não mostra o resumo de outra conversa", () => {
    state.data = { conversationId: "outra", summary: "- Outro cliente", messageCount: 3 };
    render(<AiTab conversationId="c1" />);
    expect(screen.queryByText("Outro cliente")).toBeNull();
  });

  it("avisa quando não há mensagens", () => {
    state.data = { conversationId: "c1", summary: null, messageCount: 0 };
    render(<AiTab conversationId="c1" />);
    expect(screen.getByText("Ainda não há mensagens para resumir.")).toBeTruthy();
  });
});
