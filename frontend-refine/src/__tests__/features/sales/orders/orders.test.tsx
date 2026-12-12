import { describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { NewOrderDialog } from "@/features/sales/orders/components/NewOrderDialog";
import { inTab, matches, nextStatus, summary, type Order } from "@/features/sales/orders/types";

const order = (over: Partial<Order> = {}): Order => ({
  id: "o1",
  number: 12,
  contactId: null,
  customerName: "Maria Souza",
  customerPhone: "(11) 99999-0000",
  fulfillment: "DELIVERY",
  address: "Rua A, 10",
  paymentMethod: "PIX",
  paid: false,
  status: "NEW",
  subtotal: 10,
  deliveryFee: 0,
  total: 10,
  notes: null,
  cancelReason: null,
  createdAt: new Date().toISOString(),
  statusChangedAt: new Date().toISOString(),
  items: [],
  ...over,
});

describe("regras de pedido", () => {
  it("avança pelas etapas e retirada pula a entrega", () => {
    expect(nextStatus(order())).toBe("CONFIRMED");
    expect(nextStatus(order({ status: "READY" }))).toBe("OUT_FOR_DELIVERY");
    expect(nextStatus(order({ status: "READY", fulfillment: "PICKUP" }))).toBe("DELIVERED");
    expect(nextStatus(order({ status: "DELIVERED" }))).toBeNull();
    expect(nextStatus(order({ status: "CANCELLED" }))).toBeNull();
  });

  it("separa as abas, busca e resume", () => {
    const list = [
      order(),
      order({ id: "o2", status: "PREPARING" }),
      order({ id: "o3", status: "CANCELLED" }),
    ];
    expect(list.filter((o) => inTab(o, "ACTIVE")).map((o) => o.id)).toEqual(["o2"]);
    expect(summary(list)).toEqual({ waiting: 1, active: 1, delivered: 0, cancelled: 1 });
    expect(matches(order(), "#12")).toBe(true);
    expect(matches(order(), "99999")).toBe(true);
    expect(matches(order(), "maria")).toBe(true);
    expect(matches(order(), "joão")).toBe(false);
  });
});

describe("NewOrderDialog", () => {
  it("soma itens e taxa e envia o pedido", () => {
    const onSubmit = vi.fn();
    render(<NewOrderDialog open onOpenChange={vi.fn()} products={[]} onSubmit={onSubmit} />);
    fireEvent.change(screen.getByLabelText("Cliente"), { target: { value: "Maria" } });
    fireEvent.change(screen.getByLabelText("Item 1"), { target: { value: "Camiseta" } });
    fireEvent.change(screen.getByLabelText("Quantidade 1"), { target: { value: "2" } });
    fireEvent.change(screen.getByLabelText("Preço 1"), { target: { value: "49,90" } });
    fireEvent.change(screen.getByLabelText("Endereço de entrega"), { target: { value: "Rua A" } });
    fireEvent.change(screen.getByLabelText("Taxa de entrega"), { target: { value: "5" } });
    expect(screen.getByTestId("order-total").textContent).toContain("104,80");
    fireEvent.click(screen.getByRole("button", { name: "Lançar pedido" }));
    expect(onSubmit).toHaveBeenCalledWith(
      expect.objectContaining({
        customerName: "Maria",
        fulfillment: "DELIVERY",
        deliveryFee: 5,
        items: [{ itemId: null, name: "Camiseta", quantity: 2, unitPrice: 49.9 }],
      }),
    );
  });

  it("exige endereço na entrega", () => {
    const onSubmit = vi.fn();
    render(<NewOrderDialog open onOpenChange={vi.fn()} products={[]} onSubmit={onSubmit} />);
    fireEvent.change(screen.getByLabelText("Cliente"), { target: { value: "Maria" } });
    fireEvent.change(screen.getByLabelText("Item 1"), { target: { value: "Camiseta" } });
    fireEvent.change(screen.getByLabelText("Preço 1"), { target: { value: "10" } });
    fireEvent.click(screen.getByRole("button", { name: "Lançar pedido" }));
    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByText("Informe o endereço de entrega.")).toBeTruthy();
  });
});
