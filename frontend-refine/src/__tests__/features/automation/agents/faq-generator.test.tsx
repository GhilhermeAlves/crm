import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import {
  FaqGeneratorDialog,
  canGenerateFaqs,
} from "@/features/automation/agents/components/detail/FaqGeneratorDialog";
import type { KnowledgeDocument } from "@/features/automation/agents/types/agents.types";

const { suggestMock, saveMock } = vi.hoisted(() => ({ suggestMock: vi.fn(), saveMock: vi.fn() }));

vi.mock("@/features/automation/agents/hooks/useAgents", () => ({
  useSuggestFaqs: () => ({ mutate: suggestMock, isPending: false }),
  useSaveFaqs: () => ({ mutate: saveMock, isPending: false }),
}));

const doc: KnowledgeDocument = {
  id: "d1",
  agentProfileId: "a1",
  title: "Tabela de preços",
  content: "Limpeza R$ 150,00.",
  sourceType: "FILE",
  active: true,
  createdAt: null,
  topicId: null,
  sourceUrl: null,
  processingStatus: "READY",
};

describe("FaqGeneratorDialog", () => {
  beforeEach(() => {
    suggestMock.mockReset();
    saveMock.mockReset();
  });

  it("gera, deixa desmarcar e salva só as perguntas escolhidas", () => {
    suggestMock.mockImplementation((_id: string, opts: { onSuccess: (r: unknown) => void }) =>
      opts.onSuccess({
        items: [
          { question: "Quanto custa a limpeza?", answer: "R$ 150,00." },
          { question: "Aceita Pix?", answer: "Sim." },
        ],
        partial: false,
      }),
    );
    render(<FaqGeneratorDialog document={doc} open onOpenChange={() => {}} />);

    fireEvent.click(screen.getByText("Gerar sugestões"));
    expect(suggestMock).toHaveBeenCalledWith("d1", expect.anything());
    fireEvent.click(screen.getByLabelText("Salvar a pergunta 2"));
    fireEvent.click(screen.getByText("Salvar 1 pergunta"));

    expect(saveMock).toHaveBeenCalledWith(
      {
        documentId: "d1",
        items: [{ question: "Quanto custa a limpeza?", answer: "R$ 150,00." }],
      },
      expect.anything(),
    );
  });

  it("só oferece gerar perguntas de textos e arquivos prontos", () => {
    expect(canGenerateFaqs(doc)).toBe(true);
    expect(canGenerateFaqs({ ...doc, sourceType: "FAQ" })).toBe(false);
    expect(canGenerateFaqs({ ...doc, sourceType: "SITE", processingStatus: "PROCESSING" })).toBe(
      false,
    );
  });
});
