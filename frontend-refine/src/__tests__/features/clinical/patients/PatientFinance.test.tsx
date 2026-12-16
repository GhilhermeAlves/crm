import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { PatientFinance } from "@/features/clinical/patients/components/PatientFinance";
import type { Contact } from "@/features/masterdata/contacts/types/contact.types";

const state = vi.hoisted(() => ({ dialog: {} as Record<string, unknown> }));
const transaction = (over: Record<string, unknown>) => ({
  id: "t1",
  type: "INCOME",
  description: "Prótese",
  category: "PROCEDURE",
  amountCents: 100000,
  paymentMethod: "PIX",
  dueDate: "2026-12-09",
  status: "PAID",
  ...over,
});
vi.mock("@/features/identity/auth/hooks/useAuth", () => ({
  useAuth: () => ({ user: { companyId: "co1" } }),
}));
vi.mock("@/features/identity/auth/hooks/useAuthorization", () => ({
  usePermission: () => () => true,
}));
vi.mock("@/features/clinical/budgets/hooks/useBudgets", () => ({
  budgetKeys: { all: () => ["budgets"] },
  useBudgets: () => ({ data: [] }),
}));
vi.mock("@/features/clinical/budgets/components/BudgetDetailsDialog", () => ({
  BudgetDetailsDialog: () => null,
}));
vi.mock("@/features/clinical/procedures/hooks/useProcedures", () => ({
  useProcedures: () => ({ data: [] }),
}));
vi.mock("@/features/finance/components/TransactionRowActions", () => ({
  TransactionRowActions: () => null,
}));
vi.mock("@/features/finance/components/TransactionFormDialog", () => ({
  TransactionFormDialog: (props: Record<string, unknown>) => {
    state.dialog = props;
    return null;
  },
}));
vi.mock("@/features/finance/hooks/useFinance", () => ({
  useAllTransactions: (_company: string, filters: { type: string }) => ({
    data:
      filters.type === "INCOME"
        ? [transaction({})]
        : [
            transaction({
              id: "t2",
              type: "EXPENSE",
              category: "LAB",
              description: "Pagamento laboratório",
              amountCents: 30000,
            }),
          ],
    isLoading: false,
  }),
}));

const card = (label: string) =>
  screen.getByText(label).parentElement?.textContent?.replace(/\u00a0/g, " ");

describe("PatientFinance - débitos", () => {
  beforeEach(() => {
    render(
      <QueryClientProvider client={new QueryClient()}>
        <PatientFinance contact={{ id: "c1", firstName: "Ana" } as unknown as Contact} />
      </QueryClientProvider>,
    );
  });

  it("mostra o débito do laboratório sem somar no que o paciente paga", () => {
    expect(card("Total dos pagamentos")).toContain("R$ 1.000,00");
    expect(card("Débito de laboratório")).toContain("R$ 300,00");
    expect(card("Pago menos laboratório")).toContain("R$ 700,00");
    fireEvent.click(screen.getByRole("tab", { name: "Laboratório (1)" }));
    expect(screen.getByText("Pagamento laboratório")).toBeTruthy();
    expect(screen.getByText("Laboratório")).toBeTruthy();
  });

  it("novo débito abre como despesa de laboratório do paciente", () => {
    fireEvent.click(screen.getByRole("button", { name: "Novo débito de laboratório" }));
    expect(state.dialog).toMatchObject({
      open: true,
      defaultType: "EXPENSE",
      defaultCategory: "LAB",
      lockedContact: { id: "c1", name: "Ana" },
    });
  });
});
