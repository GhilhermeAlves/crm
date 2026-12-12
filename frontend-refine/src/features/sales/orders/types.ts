export type OrderStatus =
  "NEW" | "CONFIRMED" | "PREPARING" | "READY" | "OUT_FOR_DELIVERY" | "DELIVERED" | "CANCELLED";

export type Fulfillment = "DELIVERY" | "PICKUP";

export type OrderItem = {
  id: string;
  itemId: string | null;
  name: string;
  quantity: number;
  unitPrice: number;
};

export type Order = {
  id: string;
  number: number;
  contactId: string | null;
  customerName: string;
  customerPhone: string | null;
  fulfillment: Fulfillment;
  address: string | null;
  paymentMethod: string | null;
  paid: boolean;
  status: OrderStatus;
  subtotal: number;
  deliveryFee: number;
  total: number;
  notes: string | null;
  cancelReason: string | null;
  createdAt: string;
  statusChangedAt: string;
  items: OrderItem[];
};

export type OrderRequest = {
  customerName: string;
  customerPhone: string | null;
  fulfillment: Fulfillment;
  address: string | null;
  paymentMethod: string | null;
  paid: boolean;
  deliveryFee: number | null;
  notes: string | null;
  items: { itemId: string | null; name: string; quantity: number; unitPrice: number }[];
};

/** Etapas do quadro, na ordem. */
export const FLOW: OrderStatus[] = [
  "NEW",
  "CONFIRMED",
  "PREPARING",
  "READY",
  "OUT_FOR_DELIVERY",
  "DELIVERED",
];

export const STATUS_LABEL: Record<OrderStatus, string> = {
  NEW: "Novo",
  CONFIRMED: "Confirmado",
  PREPARING: "Em preparo",
  READY: "Pronto",
  OUT_FOR_DELIVERY: "Saiu para entrega",
  DELIVERED: "Entregue",
  CANCELLED: "Cancelado",
};

export const STATUS_COLOR: Record<OrderStatus, string> = {
  NEW: "bg-sky-500",
  CONFIRMED: "bg-blue-500",
  PREPARING: "bg-amber-500",
  READY: "bg-orange-500",
  OUT_FOR_DELIVERY: "bg-violet-500",
  DELIVERED: "bg-emerald-500",
  CANCELLED: "bg-red-500",
};

export const PAYMENT_METHODS = [
  "PIX",
  "Dinheiro",
  "Cartão de crédito",
  "Cartão de débito",
  "Boleto",
  "Link de pagamento",
];

export type OrderTab = "ACTIVE" | "NEW" | "DELIVERED" | "CANCELLED" | "ALL";

const DAY = 86_400_000;

/** Próxima etapa; retirada pula "Saiu para entrega". */
export function nextStatus(order: Pick<Order, "status" | "fulfillment">): OrderStatus | null {
  if (order.status === "CANCELLED" || order.status === "DELIVERED") return null;
  let next = FLOW[FLOW.indexOf(order.status) + 1] ?? null;
  if (next === "OUT_FOR_DELIVERY" && order.fulfillment === "PICKUP") next = "DELIVERED";
  return next;
}

export function inTab(order: Order, tab: OrderTab): boolean {
  switch (tab) {
    case "ACTIVE":
      return order.status !== "NEW" && order.status !== "DELIVERED" && order.status !== "CANCELLED";
    case "NEW":
      return order.status === "NEW";
    case "DELIVERED":
      return order.status === "DELIVERED";
    case "CANCELLED":
      return order.status === "CANCELLED";
    default:
      return true;
  }
}

/** Resumo do topo: novos, em andamento, e entregues/cancelados nos últimos 30 dias. */
export function summary(orders: Order[], now = Date.now()) {
  const recent = (o: Order) => now - new Date(o.statusChangedAt).getTime() <= 30 * DAY;
  return {
    waiting: orders.filter((o) => o.status === "NEW").length,
    active: orders.filter((o) => inTab(o, "ACTIVE")).length,
    delivered: orders.filter((o) => o.status === "DELIVERED" && recent(o)).length,
    cancelled: orders.filter((o) => o.status === "CANCELLED" && recent(o)).length,
  };
}

export function matches(order: Order, search: string): boolean {
  const q = search.trim().toLowerCase();
  if (!q) return true;
  const digits = q.replace(/\D/g, "");
  return (
    order.customerName.toLowerCase().includes(q) ||
    String(order.number) === q.replace("#", "") ||
    (!!digits && (order.customerPhone ?? "").replace(/\D/g, "").includes(digits))
  );
}
