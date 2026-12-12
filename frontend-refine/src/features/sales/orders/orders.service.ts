import api from "@/lib/api";
import type { Order, OrderRequest, OrderStatus } from "./types";

const base = (companyId: string) => `/companies/${companyId}/orders`;

export const OrdersService = {
  async list(companyId: string): Promise<Order[]> {
    return (await api.get<Order[]>(base(companyId))).data;
  },
  async create(companyId: string, body: OrderRequest): Promise<Order> {
    return (await api.post<Order>(base(companyId), body)).data;
  },
  async status(companyId: string, id: string, status: OrderStatus, reason?: string) {
    return (await api.put<Order>(`${base(companyId)}/${id}/status`, { status, reason })).data;
  },
  async paid(companyId: string, id: string, paid: boolean): Promise<Order> {
    return (await api.put<Order>(`${base(companyId)}/${id}/paid`, { paid })).data;
  },
};
