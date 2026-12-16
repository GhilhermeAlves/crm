import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { PipelineSettingsDialog } from "@/features/sales/pipeline/components/PipelineSettingsDialog";

const save = vi.fn();
const settings = {
  name: "Vendas",
  staleDays: 7,
  stages: [
    { id: "s1", name: "Novo", color: null, probability: 10, staleDays: null },
    { id: "s2", name: "Proposta", color: "#112233", probability: 50, staleDays: 0 },
  ],
};
vi.mock("@/features/sales/pipeline/hooks/useBoard", () => ({
  usePipelineSettings: () => ({ data: settings }),
  useSavePipelineSettings: () => ({ mutate: save, isPending: false }),
}));

vi.mock("@/features/sales/pipeline/hooks/useOpportunities", () => ({
  useOpportunityReasons: () => ({ data: [], isLoading: false, isError: false }),
  useChangeOpportunityReason: () => ({ mutate: vi.fn(), isPending: false }),
}));

vi.mock("@/features/sales/pipeline/components/EntryRuleForm", () => ({
  EntryRuleForm: () => null,
}));

vi.mock("@/features/sales/pipeline/components/AutomationRuleForm", () => ({
  AutomationRuleForm: () => null,
}));

describe("PipelineSettingsDialog", () => {
  beforeEach(() => save.mockReset());

  it("reordena, inclui etapa e salva o funil inteiro", () => {
    render(<PipelineSettingsDialog companyId="c1" pipelineId="p1" onClose={vi.fn()} />);
    fireEvent.click(screen.getByLabelText("Descer a etapa 1"));
    fireEvent.click(screen.getByText("Adicionar etapa"));
    fireEvent.change(screen.getByLabelText("Nome da etapa 3"), { target: { value: "Visita" } });
    fireEvent.change(screen.getByLabelText("Dias para parada na etapa 1"), {
      target: { value: "" },
    });
    fireEvent.submit(screen.getByText("Salvar").closest("form")!);

    expect(save.mock.calls[0][0]).toEqual({
      name: "Vendas",
      staleDays: 7,
      stages: [
        { ...settings.stages[1], staleDays: null },
        settings.stages[0],
        { id: null, name: "Visita", color: null, probability: 0, staleDays: null },
      ],
    });
  });
});
