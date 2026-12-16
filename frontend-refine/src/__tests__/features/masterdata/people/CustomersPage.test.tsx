import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import CustomersPage from "@/app/(dashboard)/people/customers/page";

const state = vi.hoisted(() => ({ params: [] as Record<string, unknown>[] }));
const customer = {
  id: "p1",
  name: "Maria de Souza",
  taxId: "12345678909",
  mobile: "34999990000",
  customerCode: "1",
  customerSince: "2026-01-10",
  active: true,
  blocked: false,
  patient: true,
  recordNumber: "77",
  healthPlan: "Plano Teste",
  birthDate: null,
};
vi.mock("@/features/masterdata/people/hooks/usePeople", () => ({
  useHealthSegment: () => true,
  usePeoplePermissions: () => ({ canCreate: true }),
  useCustomers: (params: Record<string, unknown>) => {
    state.params.push(params);
    return {
      data: { items: [customer, { ...customer, id: "p2", name: "José", active: false }], total: 2 },
      isLoading: false,
      isError: false,
      isFetching: false,
      refetch: vi.fn(),
    };
  },
}));

describe("CustomersPage", () => {
  beforeEach(() => {
    state.params = [];
  });

  it("tem só a busca e o filtro de consulta futura", () => {
    render(<CustomersPage />);
    expect(screen.getByLabelText("Buscar paciente")).toBeTruthy();
    for (const label of ["Situação", "Bloqueio", "Convênio", "Aniversariantes do mês"]) {
      expect(screen.queryByLabelText(label)).toBeNull();
    }
    fireEvent.click(screen.getByLabelText("Com consulta futura"));
    expect(state.params.at(-1)).toMatchObject({ upcoming: true, page: 0 });
  });

  it("abre com os ativos e a busca acha também os inativos", () => {
    render(<CustomersPage />);
    expect(state.params.at(-1)).toMatchObject({ q: "", active: "true" });
    fireEvent.change(screen.getByLabelText("Buscar paciente"), { target: { value: " jose " } });
    fireEvent.click(screen.getByRole("button", { name: "Buscar" }));
    expect(state.params.at(-1)).toMatchObject({ q: "jose", active: undefined, page: 0 });
  });
});
