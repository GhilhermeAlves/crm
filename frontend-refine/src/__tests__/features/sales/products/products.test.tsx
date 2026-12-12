import { describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import type { ReactNode } from "react";
import { ProductDialog } from "@/features/sales/products/components/ProductDialog";
import { VariantsDialog } from "@/features/sales/products/components/VariantsDialog";
import {
  combinations,
  emptyDetails,
  parseMoney,
  splitValues,
} from "@/features/sales/products/types";

const wrap = (ui: ReactNode) =>
  render(<QueryClientProvider client={new QueryClient()}>{ui}</QueryClientProvider>);

describe("utilitários de produto", () => {
  it("lê preço no formato brasileiro", () => {
    expect(parseMoney("49,90")).toBe(49.9);
    expect(parseMoney("R$ 1.234,56")).toBe(1234.56);
    expect(parseMoney("4990")).toBe(4990);
    expect(parseMoney("")).toBeNull();
    expect(parseMoney("abc")).toBeNull();
  });

  it("monta as combinações das opções", () => {
    expect(splitValues("P, M ,, P")).toEqual(["P", "M"]);
    expect(
      combinations([
        { name: "Tamanho", values: ["P", "M"] },
        { name: "Cor", values: ["Azul"] },
      ]),
    ).toEqual(["P / Azul", "M / Azul"]);
    expect(combinations([])).toEqual([]);
  });
});

describe("ProductDialog", () => {
  it("cria com preço em reais, categoria nova e estoque controlado", () => {
    const onSubmit = vi.fn();
    wrap(
      <ProductDialog
        open
        onOpenChange={vi.fn()}
        companyId="c1"
        item={null}
        details={null}
        categories={["Roupas"]}
        onSubmit={onSubmit}
      />,
    );
    fireEvent.change(screen.getByLabelText("Nome"), { target: { value: "Camiseta" } });
    fireEvent.change(screen.getByLabelText("Preço"), { target: { value: "49,90" } });
    fireEvent.click(screen.getByText("Nova categoria"));
    fireEvent.change(screen.getByLabelText("Nova categoria"), { target: { value: "Planos" } });
    fireEvent.click(screen.getByRole("button", { name: "Criar" }));
    fireEvent.click(screen.getByLabelText("Controlar estoque"));
    fireEvent.change(screen.getByLabelText("Quantidade em estoque"), { target: { value: "10" } });
    fireEvent.click(screen.getByRole("button", { name: "Criar produto" }));

    expect(onSubmit).toHaveBeenCalledWith(
      expect.objectContaining({
        name: "Camiseta",
        price: 49.9,
        category: "Planos",
        trackStock: true,
        quantity: 10,
        showInStore: true,
      }),
      false,
    );
  });

  it("Salvar e cadastrar variações pede para abrir as variações", () => {
    const onSubmit = vi.fn();
    wrap(
      <ProductDialog
        open
        onOpenChange={vi.fn()}
        companyId="c1"
        item={null}
        details={null}
        categories={[]}
        onSubmit={onSubmit}
      />,
    );
    fireEvent.change(screen.getByLabelText("Nome"), { target: { value: "Camiseta" } });
    fireEvent.click(screen.getByRole("button", { name: /Salvar e cadastrar variações/ }));
    expect(onSubmit.mock.calls[0][1]).toBe(true);
  });
});

describe("VariantsDialog", () => {
  it("gera as combinações e salva com estoque e preço próprios", () => {
    const onSave = vi.fn();
    wrap(
      <VariantsDialog
        open
        onOpenChange={vi.fn()}
        productName="Camiseta"
        productPrice={49.9}
        details={emptyDetails("i1")}
        onSave={onSave}
      />,
    );
    fireEvent.click(screen.getByRole("button", { name: "Adicionar opção" }));
    fireEvent.change(screen.getByLabelText("Nome da opção 1"), { target: { value: "Tamanho" } });
    fireEvent.change(screen.getByLabelText("Valores da opção 1"), { target: { value: "P, M" } });
    fireEvent.click(screen.getByRole("button", { name: "Gerar combinações" }));
    fireEvent.change(screen.getByLabelText("Estoque de P"), { target: { value: "4" } });
    fireEvent.change(screen.getByLabelText("Preço de M"), { target: { value: "59,90" } });
    fireEvent.click(screen.getByRole("button", { name: "Salvar variações" }));

    const saved = onSave.mock.calls[0][0];
    expect(saved.options).toEqual([{ name: "Tamanho", values: ["P", "M"] }]);
    expect(saved.variants).toEqual([
      { id: null, name: "P", sku: null, price: null, stock: 4, active: true },
      { id: null, name: "M", sku: null, price: 59.9, stock: null, active: true },
    ]);
  });
});
