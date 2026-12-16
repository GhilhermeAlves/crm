import { describe, it, expect, vi } from "vitest";
import { act, cleanup, fireEvent, render, screen } from "@testing-library/react";
import { BudgetFormDialog } from "@/features/clinical/budgets/components/BudgetFormDialog";
import type { BudgetDetail } from "@/features/clinical/budgets/types/budget.types";
import { budgetName } from "@/features/clinical/budgets/utils/budget-name";
import type { PatientProcedureResponse } from "@/features/clinical/procedures/types/procedure.types";

const { createMutate, updateMutate, deleteMutate, drawer, procedures } = vi.hoisted(() => ({
  createMutate: vi.fn(),
  updateMutate: vi.fn(),
  deleteMutate: vi.fn(),
  drawer: { props: {} as Record<string, unknown> },
  procedures: { value: [] as unknown[] },
}));

vi.mock("@/features/identity/modules/hooks/useIsDentalClinic", () => ({
  useIsDentalClinic: () => true,
}));

vi.mock("@/features/clinical/procedures/hooks/useProcedures", () => ({
  useProcedures: () => ({ data: procedures.value }),
  useDeleteProcedure: () => ({ mutate: deleteMutate, isPending: false }),
}));

vi.mock("@/features/clinical/procedures/components/ProcedureDrawer", () => ({
  ProcedureDrawer: (props: Record<string, unknown>) => {
    drawer.props = props;
    return null;
  },
}));

vi.mock("@/features/clinical/budgets/hooks/useBudgets", () => ({
  useCreateBudget: () => ({ mutate: createMutate, isPending: false }),
  useUpdateBudget: () => ({ mutate: updateMutate, isPending: false }),
}));

function proc(overrides: Partial<PatientProcedureResponse>): PatientProcedureResponse {
  return {
    id: "p1",
    contactId: "c1",
    catalogItemId: "s1",
    name: "Restauração",
    category: null,
    state: "PLANNED",
    dentition: "PERMANENT",
    priceCents: 15000,
    professionalId: null,
    professionalName: null,
    notes: null,
    performedAt: null,
    teeth: [{ tooth: 11, faces: ["M"] }],
    transaction: null,
    budget: null,
    generateTransactionOnDone: false,
    createdAt: "2026-10-20T10:00:00",
    updatedAt: "2026-10-20T10:00:00",
    ...overrides,
  };
}

function renderForm() {
  render(<BudgetFormDialog companyId="co1" contactId="c1" open onOpenChange={vi.fn()} />);
}

const text = (id: string) => screen.getByTestId(id).textContent?.replace(/ /g, " ");

describe("BudgetFormDialog", () => {
  it("calcula subtotal e total ao marcar itens e digitar desconto", () => {
    procedures.value = [
      proc({ id: "p1", name: "Restauração", priceCents: 15000 }),
      proc({ id: "p2", name: "Limpeza", priceCents: 10000, teeth: [] }),
      proc({ id: "p3", name: "Já orçado", budget: { id: "b9", title: "X", status: "DRAFT" } }),
      proc({ id: "p4", name: "Feito", state: "DONE" }),
    ];
    renderForm();
    expect(screen.queryByText(/Já orçado/)).toBeNull();
    expect(screen.queryByText(/Feito/)).toBeNull();
    fireEvent.click(screen.getByRole("checkbox", { name: "Restauração — 11 (M)" }));
    fireEvent.click(screen.getByRole("checkbox", { name: "Limpeza — Boca toda" }));
    expect(text("budget-subtotal")).toBe("R$ 250,00");
    fireEvent.change(screen.getByLabelText("Desconto (R$)"), { target: { value: "50" } });
    expect(text("budget-total")).toBe("R$ 200,00");

    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));
    expect(createMutate).toHaveBeenCalledWith(
      {
        title: "Restauração e Limpeza",
        procedureIds: ["p1", "p2"],
        discountCents: 5000,
        notes: null,
        itemPrices: { p1: 15000, p2: 10000 },
      },
      expect.anything(),
    );
  });

  it("desconto maior que o subtotal desabilita salvar e mostra aviso", () => {
    procedures.value = [proc({})];
    renderForm();
    fireEvent.click(screen.getByRole("checkbox", { name: "Restauração — 11 (M)" }));
    const save = screen.getByRole("button", { name: "Salvar" }) as HTMLButtonElement;
    expect(save.disabled).toBe(false);
    fireEvent.change(screen.getByLabelText("Desconto (R$)"), { target: { value: "200" } });
    expect(save.disabled).toBe(true);
    expect(screen.getByText("O desconto não pode ser maior que o subtotal.")).toBeTruthy();
  });

  it("sem procedimentos disponíveis mostra a orientação", () => {
    procedures.value = [];
    renderForm();
    expect(
      screen.getByText('Nenhum procedimento "A realizar" disponível. Inclua um novo abaixo.'),
    ).toBeTruthy();
    expect((screen.getByRole("button", { name: "Salvar" }) as HTMLButtonElement).disabled).toBe(
      true,
    );
  });
});

describe("BudgetFormDialog - refetch", () => {
  it("preserva as observações digitadas quando o budget muda de referência (mesmo id)", () => {
    procedures.value = [proc({})];
    const make = () => ({
      id: "b1",
      contactId: "c1",
      title: "Original",
      status: "DRAFT" as const,
      subtotalCents: 15000,
      discountCents: 0,
      totalCents: 15000,
      notes: null,
      paymentMethod: null,
      installments: null,
      firstDueDate: null,
      approvedAt: null,
      lostAt: null,
      items: [],
      installmentsList: [],
      updatedAt: "2026-10-20T10:00:00",
      updatedByName: null,
    });
    const ui = (b: ReturnType<typeof make>) => (
      <BudgetFormDialog companyId="co1" contactId="c1" open onOpenChange={vi.fn()} budget={b} />
    );
    const { rerender } = render(ui(make()));
    fireEvent.change(screen.getByLabelText("Observações"), { target: { value: "Editado" } });
    rerender(ui(make()));
    expect((screen.getByLabelText("Observações") as HTMLTextAreaElement).value).toBe("Editado");
  });
});

describe("BudgetFormDialog - procedimentos", () => {
  const budgetOf = (title: string) => ({
    id: "b1",
    contactId: "c1",
    title,
    status: "DRAFT" as const,
    subtotalCents: 15000,
    discountCents: 0,
    totalCents: 15000,
    notes: null,
    paymentMethod: null,
    installments: null,
    firstDueDate: null,
    approvedAt: null,
    lostAt: null,
    items: [{ procedureId: "p1", name: "Restauração", priceCents: 15000 }],
    installmentsList: [],
    updatedAt: "2026-10-20T10:00:00",
    updatedByName: null,
  });
  const draft = { id: "b1", title: "x", status: "DRAFT" as const };
  const open = (title: string, onOpenChange = vi.fn()) => {
    const budget = budgetOf(title) as unknown as BudgetDetail;
    render(
      <BudgetFormDialog
        companyId="co1"
        contactId="c1"
        open
        onOpenChange={onOpenChange}
        budget={budget}
      />,
    );
    return onOpenChange;
  };
  const savedTitle = () => {
    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));
    return updateMutate.mock.calls.at(-1)![0].payload.title;
  };

  it("nome dado à mão continua; nome automático acompanha os procedimentos", () => {
    procedures.value = [
      proc({ id: "p1", budget: draft }),
      proc({ id: "p2", name: "Limpeza", teeth: [] }),
    ];
    open("Opção 1");
    fireEvent.click(screen.getByRole("checkbox", { name: "Limpeza — Boca toda" }));
    expect(savedTitle()).toBe("Opção 1");
    cleanup();
    open("Restauração");
    fireEvent.click(screen.getByRole("checkbox", { name: "Limpeza — Boca toda" }));
    expect(savedTitle()).toBe("Restauração e Limpeza");
  });

  it("lápis abre o procedimento e o preço novo entra no orçamento", () => {
    procedures.value = [proc({ id: "p1", budget: draft })];
    open("Restauração");
    fireEvent.click(screen.getByRole("button", { name: "Editar Restauração" }));
    expect(drawer.props).toMatchObject({ open: true, procedure: { id: "p1" } });
    act(() =>
      (drawer.props.onUpdated as (p: unknown) => void)(proc({ id: "p1", priceCents: 20000 })),
    );
    expect(text("budget-subtotal")).toBe("R$ 200,00");
  });

  it("lixeira pede confirmação e fecha quando o orçamento some junto", () => {
    procedures.value = [proc({ id: "p1", budget: draft })];
    deleteMutate.mockImplementation((_id, options) => options.onSuccess());
    const onOpenChange = open("Restauração");
    fireEvent.click(screen.getByRole("button", { name: "Excluir Restauração" }));
    expect(deleteMutate).not.toHaveBeenCalled();
    expect(screen.getByText(/o orçamento também será excluído/)).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Excluir" }));
    expect(deleteMutate).toHaveBeenCalledWith("p1", expect.anything());
    expect(onOpenChange).toHaveBeenCalledWith(false);
  });
});

describe("budgetName", () => {
  it("resume os procedimentos sem repetir nomes", () => {
    expect(budgetName(["Implante"])).toBe("Implante");
    expect(budgetName(["Implante", "Implante"])).toBe("Implante");
    expect(budgetName(["Implante", "Coroa"])).toBe("Implante e Coroa");
    expect(budgetName(["Implante", "Coroa", "Limpeza"])).toBe("Implante e mais 2");
    expect(budgetName(["a".repeat(200), "b", "c"])).toHaveLength(160);
  });
});
