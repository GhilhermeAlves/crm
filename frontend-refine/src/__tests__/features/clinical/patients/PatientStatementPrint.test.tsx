import { beforeEach, expect, it, vi } from "vitest";
import { render, screen } from "@testing-library/react";
import PatientStatementPrintPage from "@/app/(print)/patients/[id]/financeiro/imprimir/page";

const state = vi.hoisted(() => ({ query: "" }));
vi.mock("next/navigation", () => ({
  useParams: () => ({ id: "c1" }),
  useSearchParams: () => new URLSearchParams(state.query),
}));
vi.mock("@/features/identity/auth/hooks/useCompanyId", () => ({ useCompanyId: () => "co1" }));
vi.mock("@/features/clinical/patients/hooks/usePatient", () => ({
  usePatient: () => ({ data: { firstName: "Ana" } }),
}));
vi.mock("@/features/clinical/budgets/hooks/useBudgets", () => ({
  useBudgets: () => ({ data: [] }),
}));
vi.mock("@/features/clinical/patients/components/print/PrintHeader", () => ({
  PrintHeader: ({ title }: { title: string }) => <h1>{title}</h1>,
  useClinicHeader: () => ({ clinic: null, settled: true }),
}));
vi.mock("@/features/finance/hooks/useFinance", () => ({
  useAllTransactions: (company: string | null, { type }: { type: string }) => ({
    isLoading: false,
    isSuccess: !!company,
    isError: false,
    data: company
      ? [
          {
            id: type,
            type,
            category: type === "INCOME" ? "PROCEDURE" : "LAB",
            description: type === "INCOME" ? "Prótese" : "Pagamento laboratório",
            amountCents: type === "INCOME" ? 100000 : 30000,
            paymentMethod: "PIX",
            dueDate: "2026-12-09",
            status: "PAID",
          },
        ]
      : undefined,
  }),
}));

beforeEach(() => {
  window.print = vi.fn();
});

it("extrato da clínica mostra o débito e a sobra", () => {
  state.query = "debitos=1";
  render(<PatientStatementPrintPage />);
  expect(screen.getByText("Extrato do paciente (uso interno)")).toBeTruthy();
  expect(screen.getByText("Pagamento laboratório")).toBeTruthy();
  expect(screen.getByText(/700,00/)).toBeTruthy();
  expect(window.print).toHaveBeenCalled();
});

it("extrato do paciente não mostra o custo da clínica", () => {
  state.query = "";
  render(<PatientStatementPrintPage />);
  expect(screen.getByText("Prótese")).toBeTruthy();
  expect(screen.queryByText("Pagamento laboratório")).toBeNull();
});
