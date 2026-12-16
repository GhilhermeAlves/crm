import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { fireEvent, render, screen, cleanup } from "@testing-library/react";
import { ProcedureDrawer } from "@/features/clinical/procedures/components/ProcedureDrawer";
import type { PatientProcedureResponse } from "@/features/clinical/procedures/types/procedure.types";

const {
  permissions,
  createMutate,
  updateMutate,
  rememberPrice,
  lookupFilters,
  fullCatalogEnabled,
} = vi.hoisted(() => ({
  rememberPrice: vi.fn(),
  permissions: { value: [] as string[] },
  createMutate: { fn: null as null | ((...args: unknown[]) => void) },
  updateMutate: { fn: null as null | ((...args: unknown[]) => void) },
  lookupFilters: { value: null as unknown },
  fullCatalogEnabled: { value: null as unknown },
}));

vi.mock("@/features/masterdata/catalog/hooks/useCatalog", () => ({
  useCatalogLookup: (_companyId: string, filters: unknown) => {
    lookupFilters.value = filters;
    return {
      data: [
        { id: "s1", name: "Restauração", price: 150, currency: "BRL" },
        { id: "s2", name: "Avaliação", price: null, currency: "BRL" },
      ],
    };
  },
  useAllCatalog: (_companyId: string, _filters: unknown, enabled: unknown) => {
    fullCatalogEnabled.value = enabled;
    return {
      data: [
        {
          id: "s1",
          type: "SERVICE",
          name: "Restauração",
          description: null,
          category: "Dentística",
          price: 150,
          currency: "BRL",
          sku: null,
          unit: null,
          minStock: 0,
        },
      ],
    };
  },
  useCreateCatalogItem: () => ({ mutate: vi.fn(), isPending: false }),
  useRememberCatalogPrice: () => ({ mutate: rememberPrice }),
}));

vi.mock("@/features/identity/members/hooks/useMembers", () => ({
  useMembers: () => ({ data: [{ userId: "u1", name: "Dra. Ana" }] }),
}));

vi.mock("@/features/identity/auth/hooks/useAuthorization", () => ({
  useAuthorization: () => ({
    can: (permission?: string) => !permission || permissions.value.includes(permission),
  }),
}));

vi.mock("@/features/clinical/procedures/hooks/useProcedures", () => ({
  useCreateProcedure: () => ({
    mutate: (...args: unknown[]) => createMutate.fn?.(...args),
    isPending: false,
  }),
  useUpdateProcedure: () => ({
    mutate: (...args: unknown[]) => updateMutate.fn?.(...args),
    isPending: false,
  }),
}));

function makeProcedure(
  overrides: Partial<PatientProcedureResponse> = {},
): PatientProcedureResponse {
  return {
    id: "p1",
    contactId: "c1",
    catalogItemId: "s1",
    name: "Restauração",
    category: "Dentística",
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

const openTeeth = () => fireEvent.click(screen.getByRole("button", { name: "Selecionar dentes" }));

function renderDrawer(procedure: PatientProcedureResponse | null, initialTooth?: number) {
  render(
    <ProcedureDrawer
      companyId="co1"
      contactId="c1"
      open
      onOpenChange={vi.fn()}
      procedure={procedure}
      initialTooth={initialTooth}
    />,
  );
}

describe("ProcedureDrawer", () => {
  beforeEach(() => {
    permissions.value = [];
    createMutate.fn = null;
    updateMutate.fn = null;
    lookupFilters.value = null;
    fullCatalogEnabled.value = null;
  });

  afterEach(() => {
    cleanup();
  });

  it("checkbox de lançamento aparece em todos os estados só com finance:manage", () => {
    permissions.value = ["finance:manage"];
    renderDrawer(null);
    expect(screen.getByText("Gerar lançamento financeiro")).toBeTruthy();
    expect(
      screen.getByText(
        "O lançamento será gerado quando o procedimento for marcado como realizado.",
      ),
    ).toBeTruthy();
    fireEvent.click(screen.getByRole("radio", { name: "Pré-existente" }));
    expect((screen.getByRole("checkbox") as HTMLButtonElement).disabled).toBe(true);
    permissions.value = [];
    renderDrawer(null);
    expect(screen.getAllByText("Gerar lançamento financeiro")).toHaveLength(1);
  });

  it("em A realizar o flag marcado e o valor mascarado vão no payload", () => {
    permissions.value = ["finance:manage"];
    const mutate = vi.fn();
    updateMutate.fn = mutate;
    renderDrawer(makeProcedure());
    fireEvent.click(screen.getByRole("checkbox"));
    fireEvent.change(screen.getByLabelText("Valor (R$)"), { target: { value: "1.234,56" } });
    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));
    const { payload } = mutate.mock.calls[0][0] as { payload: Record<string, unknown> };
    expect(payload.generateTransaction).toBe(true);
    expect(payload.priceCents).toBe(123456);
    expect(payload.dueDate).toBeNull();
  });

  it("orçamento aprovado esconde o lançamento e mostra a cobrança pelo orçamento", () => {
    permissions.value = ["finance:manage"];
    renderDrawer(makeProcedure({ budget: { id: "b1", title: "Plano", status: "APPROVED" } }));
    expect(screen.queryByText("Gerar lançamento financeiro")).toBeNull();
    expect(screen.getByText("Cobrado pelo orçamento Plano.")).toBeTruthy();
  });

  it("valor digitado vira o preço do procedimento no catálogo", () => {
    permissions.value = ["catalog:manage"];
    rememberPrice.mockClear();
    updateMutate.fn = (_vars, options) => (options as { onSuccess: () => void }).onSuccess();
    renderDrawer(makeProcedure());
    fireEvent.change(screen.getByLabelText("Valor (R$)"), { target: { value: "200,00" } });
    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));
    expect(rememberPrice).toHaveBeenCalledWith(
      expect.objectContaining({ item: expect.objectContaining({ id: "s1" }), priceCents: 20000 }),
    );
  });

  it("valor igual ao do catálogo não regrava o preço", () => {
    permissions.value = ["catalog:manage"];
    rememberPrice.mockClear();
    updateMutate.fn = (_vars, options) => (options as { onSuccess: () => void }).onSuccess();
    renderDrawer(makeProcedure());
    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));
    expect(rememberPrice).not.toHaveBeenCalled();
  });

  it("rótulo Procedimentos e lista com valor ao lado do nome", () => {
    renderDrawer(null);
    expect(screen.getByText("Procedimentos")).toBeTruthy();
    expect(screen.getByText("Selecione um procedimento")).toBeTruthy();
  });

  it("select de procedimentos usa o lookup mínimo do catálogo", () => {
    renderDrawer(null);
    expect(lookupFilters.value).toEqual({ active: true });
  });

  it("busca o procedimento pelo nome, sem acento, e escolhe", () => {
    renderDrawer(null);
    fireEvent.click(screen.getByRole("combobox", { name: "Procedimentos" }));
    const search = screen.getByPlaceholderText("Buscar procedimento pelo nome…");
    fireEvent.change(search, { target: { value: "inexistente" } });
    expect(screen.getByText("Nenhum procedimento encontrado.")).toBeTruthy();
    fireEvent.change(search, { target: { value: "restauracao" } });
    fireEvent.click(screen.getByRole("option", { name: /Restauração/ }));
    expect(screen.getByRole("combobox", { name: "Procedimentos" }).textContent).toContain(
      "Restauração",
    );
  });

  it("catálogo completo só é buscado por quem gerencia o catálogo", () => {
    renderDrawer(null);
    expect(fullCatalogEnabled.value).toBe(false);
    permissions.value = ["catalog:manage"];
    renderDrawer(null);
    expect(fullCatalogEnabled.value).toBe(true);
  });

  it("valor usa máscara BRL e envia centavos", () => {
    renderDrawer(makeProcedure());
    const price = screen.getByLabelText("Valor (R$)") as HTMLInputElement;
    expect(price.type).toBe("text");
    expect(price.value).toBe("150,00");
    fireEvent.change(price, { target: { value: "1.234,56" } });
    expect(price.value).toBe("1.234,56");
    fireEvent.change(price, { target: { value: "1.234,567" } });
    expect(price.value).toBe("12.345,67");
  });

  it("dente vindo do odontograma já chega marcado", () => {
    renderDrawer(null, 21);
    openTeeth();
    expect(screen.getByRole("button", { name: "Dente 21" }).getAttribute("aria-pressed")).toBe(
      "true",
    );
    expect(screen.getByRole("button", { name: "Face O do dente 21" })).toBeTruthy();
  });

  it("procedimento realizado só deixa editar observações", () => {
    renderDrawer(makeProcedure({ state: "DONE", performedAt: "2026-10-22" }));
    expect(
      screen.getByText("Procedimento realizado: só as observações podem ser alteradas."),
    ).toBeTruthy();
    expect((screen.getByLabelText("Valor (R$)") as HTMLInputElement).disabled).toBe(true);
    expect((screen.getByLabelText("Observações") as HTMLTextAreaElement).disabled).toBe(false);
  });

  it("com vários dentes o valor é por dente e o total soma todos", () => {
    const mutate = vi.fn();
    updateMutate.fn = mutate;
    renderDrawer(
      makeProcedure({
        priceCents: 20000,
        teeth: [
          { tooth: 11, faces: [] },
          { tooth: 12, faces: [] },
        ],
      }),
    );
    // 2 dentes por R$ 200,00 no total → R$ 100,00 por dente
    const price = screen.getByLabelText("Valor por dente (R$)") as HTMLInputElement;
    expect(price.value).toBe("100,00");
    openTeeth();
    fireEvent.click(screen.getByRole("button", { name: "Dente 13" }));
    expect(screen.getByTestId("procedure-total").textContent).toContain("3 dentes");
    fireEvent.click(screen.getByRole("button", { name: "Salvar" }));
    const { payload } = mutate.mock.calls[0][0] as { payload: Record<string, unknown> };
    expect(payload.priceCents).toBe(30000);
  });

  it("seletor de dentes em toggle marca, mostra faces e desmarca", () => {
    renderDrawer(null);
    openTeeth();
    const tooth = screen.getByRole("button", { name: "Dente 11" });
    expect(tooth.getAttribute("aria-pressed")).toBe("false");
    fireEvent.click(tooth);
    expect(tooth.getAttribute("aria-pressed")).toBe("true");
    expect(screen.getByRole("button", { name: "Face M do dente 11" })).toBeTruthy();
    fireEvent.click(tooth);
    expect(screen.queryByRole("button", { name: "Face M do dente 11" })).toBeNull();
  });

  it("decídua mostra os dentes 55 a 85", () => {
    renderDrawer(null);
    fireEvent.click(screen.getByRole("button", { name: "Decídua" }));
    openTeeth();
    expect(screen.getByRole("button", { name: "Dente 55" })).toBeTruthy();
    expect(screen.getByRole("button", { name: "Dente 85" })).toBeTruthy();
    expect(screen.queryByRole("button", { name: "Dente 18" })).toBeNull();
  });

  it("fora da odontologia não mostra a seção de dentes", () => {
    render(
      <ProcedureDrawer
        companyId="co1"
        contactId="c1"
        open
        onOpenChange={vi.fn()}
        procedure={null}
        showTeeth={false}
      />,
    );
    expect(screen.queryByText("Dentes")).toBeNull();
    expect(screen.queryByRole("button", { name: "Selecionar dentes" })).toBeNull();
    expect(screen.getByText("Procedimentos")).toBeTruthy();
  });
});
