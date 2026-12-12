import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { apiMessage } from "@/features/sales/products/services/products.service";
import { OrdersService } from "./orders.service";
import type { Order, OrderRequest, OrderStatus } from "./types";

const key = (companyId: string | null) => ["orders", companyId];

export function useOrders(companyId: string | null) {
  return useQuery({
    queryKey: key(companyId),
    queryFn: () => OrdersService.list(companyId as string),
    enabled: !!companyId,
    refetchInterval: 30_000,
  });
}

/** Troca o pedido na lista sem buscar tudo de novo. */
function useReplace(companyId: string | null) {
  const client = useQueryClient();
  return (order: Order) =>
    client.setQueryData<Order[]>(key(companyId), (list) => {
      const rest = (list ?? []).filter((o) => o.id !== order.id);
      return [order, ...rest].sort((a, b) => b.createdAt.localeCompare(a.createdAt));
    });
}

export function useCreateOrder(companyId: string | null) {
  const replace = useReplace(companyId);
  return useMutation({
    mutationFn: (body: OrderRequest) => OrdersService.create(companyId as string, body),
    onSuccess: (order) => {
      replace(order);
      toast.success(`Pedido #${order.number} lançado`);
    },
    onError: (e) => toast.error(apiMessage(e, "Não foi possível lançar o pedido.")),
  });
}

export function useOrderStatus(companyId: string | null) {
  const replace = useReplace(companyId);
  return useMutation({
    mutationFn: (v: { id: string; status: OrderStatus; reason?: string }) =>
      OrdersService.status(companyId as string, v.id, v.status, v.reason),
    onSuccess: replace,
    onError: (e) => toast.error(apiMessage(e, "Não foi possível mudar a etapa.")),
  });
}

export function useOrderPaid(companyId: string | null) {
  const replace = useReplace(companyId);
  return useMutation({
    mutationFn: (v: { id: string; paid: boolean }) =>
      OrdersService.paid(companyId as string, v.id, v.paid),
    onSuccess: replace,
    onError: (e) => toast.error(apiMessage(e, "Não foi possível atualizar o pagamento.")),
  });
}
