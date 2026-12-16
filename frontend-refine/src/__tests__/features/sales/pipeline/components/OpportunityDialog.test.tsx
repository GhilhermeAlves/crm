import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { ItemsTab } from "@/features/sales/pipeline/components/detail/ItemsTab";
import { OpportunityDialog } from "@/features/sales/pipeline/components/detail/OpportunityDialog";
import type { OpportunityDetails } from "@/features/sales/pipeline/types/pipeline.types";

const move = vi.fn();
const change = vi.fn();
let allowed: string[] = [];
let details: OpportunityDetails | undefined;

vi.mock("@/features/identity/auth/hooks/useAuthorization", () => ({
  useAuthorization: () => ({ can: (permission: string) => allowed.includes(permission) }),
}));
vi.mock("@/features/sales/pipeline/hooks/useBoard", () => ({
  useMoveCard: () => ({ mutate: move, isPending: false }),
  useOpportunityAssignees: () => ({ data: [] }),
}));
vi.mock("@/features/sales/pipeline/hooks/useDetails", () => ({
  useOpportunityDetails: () => ({ data: details, isError: !details }),
  useUpdateOpportunity: () => ({ mutate: vi.fn(), isPending: false }),
  useChangeItem: () => ({ mutate: change, isPending: false }),
}));
vi.mock("@/features/sales/pipeline/hooks/useOpportunities", () => ({
  useReopenOpportunity: () => ({ mutate: vi.fn(), isPending: false }),
}));
vi.mock("@/features/masterdata/catalog/hooks/useCatalog", () => ({
  useCatalogLookup: () => ({ data: [{ id: "p1", name: "Limpeza", price: 120, currency: "BRL" }] }),
}));

function sample(): OpportunityDetails {
  return {
    opportunity: {
      id: "o1",
      companyId: "c1",
      title: "Implante",
      value: 100,
      contactId: "k1",
      pipelineId: "f1",
      stageId: "s1",
      stageName: "Novo",
      probability: 10,
      assignedTo: null,
      expectedCloseDate: null,
      status: "OPEN",
      wonAt: null,
      lostAt: null,
      lossReason: null,
      notes: null,
      createdAt: "2026-12-10T10:00:00",
      updatedAt: "2026-12-10T10:00:00",
    },
    summary: {
      number: 7,
      pipelineName: "Vendas",
      contactName: "João",
      assigneeName: null,
      stageEnteredAt: "2026-12-10T10:00:00",
    },
    stages: [
      { id: "s1", name: "Novo", color: null, probability: 10, enteredAt: null },
      { id: "s2", name: "Proposta", color: null, probability: 50, enteredAt: null },
    ],
    items: [],
    conversationId: null,
  };
}

const open = () =>
  render(<OpportunityDialog companyId="c1" id="o1" onConclude={vi.fn()} onClose={vi.fn()} />);

describe("OpportunityDialog", () => {
  beforeEach(() => {
    move.mockReset();
    change.mockReset();
    details = sample();
    allowed = ["opportunity:move", "opportunity:update", "opportunity:lose"];
  });

  it("move pela trilha e esconde o que a pessoa não pode ver", () => {
    open();
    expect(screen.getByText("Implante")).toBeTruthy();
    expect(screen.queryByText("Conversa")).toBeNull();
    expect(screen.queryByText("Marcar como ganha")).toBeNull();
    fireEvent.click(screen.getByText("Proposta"));
    expect(move.mock.calls[0][0]).toMatchObject({ stageId: "s2", card: { id: "o1" } });
  });

  it("sem permissão é só leitura; com Atendimento, mostra a conversa", () => {
    allowed = ["omnichannel:read"];
    open();
    expect(screen.getByText("Conversa")).toBeTruthy();
    expect(screen.queryByText("Salvar")).toBeNull();
    fireEvent.click(screen.getByText("Proposta"));
    expect(move).not.toHaveBeenCalled();
  });

  it("avisa quando o link é de uma oportunidade que não existe", () => {
    details = undefined;
    open();
    expect(screen.getByRole("alert").textContent).toContain("Não foi possível abrir");
  });

  it("inclui produto com o preço digitado, sem trazer o do catálogo", () => {
    render(<ItemsTab companyId="c1" details={sample()} canEdit />);
    fireEvent.change(screen.getByLabelText("Produto ou serviço"), { target: { value: "p1" } });
    fireEvent.change(screen.getByLabelText("Quantidade"), { target: { value: "2" } });
    const price = document.querySelector<HTMLInputElement>("#item-price")!;
    expect(price.value).toBe("");
    expect(price.required).toBe(true);
    fireEvent.change(price, { target: { value: "95.5" } });
    fireEvent.submit(screen.getByText("Incluir").closest("form")!);
    expect(change.mock.calls[0][0]).toEqual({
      type: "add",
      catalogItemId: "p1",
      quantity: 2,
      unitPrice: 95.5,
    });
  });
});
