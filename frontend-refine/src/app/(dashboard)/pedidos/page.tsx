"use client";

import { useMemo, useState } from "react";
import { ChevronRight, Plus, Search, ShoppingBag } from "lucide-react";
import { ErrorCard } from "@/components/common/ErrorCard";
import { PageTitle } from "@/components/common/PageTitle";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { NewOrderDialog } from "@/features/sales/orders/components/NewOrderDialog";
import { OrderDialog } from "@/features/sales/orders/components/OrderDialog";
import { StatusBadge, when } from "@/features/sales/orders/components/OrderParts";
import {
  FLOW,
  STATUS_COLOR,
  STATUS_LABEL,
  inTab,
  matches,
  nextStatus,
  summary,
  type Order,
  type OrderTab,
} from "@/features/sales/orders/types";
import {
  useCreateOrder,
  useOrderPaid,
  useOrderStatus,
  useOrders,
} from "@/features/sales/orders/useOrders";
import { useProducts } from "@/features/sales/products/hooks/useProducts";
import { formatMoney } from "@/features/sales/products/types";
import { cn } from "@/lib/utils";

const TABS: { key: OrderTab; label: string }[] = [
  { key: "ACTIVE", label: "Em andamento" },
  { key: "NEW", label: "Novos" },
  { key: "DELIVERED", label: "Entregues" },
  { key: "CANCELLED", label: "Cancelados" },
  { key: "ALL", label: "Todos" },
];

const isToday = (iso: string) => new Date(iso).toDateString() === new Date().toDateString();

export default function OrdersPage() {
  const { user } = useAuth();
  const companyId = user?.companyId ?? null;
  const { can } = useAuthorization();
  const allowed = can("opportunity:read");
  const canEdit = can("opportunity:update");
  const orders = useOrders(allowed ? companyId : null);
  const products = useProducts(canEdit ? companyId : null);
  const create = useCreateOrder(companyId);
  const status = useOrderStatus(companyId);
  const paid = useOrderPaid(companyId);

  const [tab, setTab] = useState<OrderTab>("ACTIVE");
  const [view, setView] = useState<"list" | "board">("list");
  const [search, setSearch] = useState("");
  const [creating, setCreating] = useState(false);
  const [openId, setOpenId] = useState<string | null>(null);

  const all = useMemo(() => orders.data ?? [], [orders.data]);
  const found = all.filter((o) => matches(o, search));
  const shown = found.filter((o) => inTab(o, tab));
  const counts = Object.fromEntries(
    TABS.map((t) => [t.key, found.filter((o) => inTab(o, t.key)).length]),
  ) as Record<OrderTab, number>;
  const top = summary(all);
  const open = all.find((o) => o.id === openId) ?? null;

  if (!allowed) {
    return (
      <p className="py-12 text-center text-muted-foreground">Você não tem acesso aos pedidos.</p>
    );
  }

  const advance = (o: Order) => {
    const next = nextStatus(o);
    if (next) status.mutate({ id: o.id, status: next });
  };

  const empty = (
    <div className="flex flex-col items-center gap-2 py-16 text-center">
      <span className="rounded-lg border p-2">
        <ShoppingBag className="h-5 w-5" />
      </span>
      <p className="font-medium">Nenhum pedido aqui</p>
      <p className="max-w-xs text-sm text-muted-foreground">
        Lance os pedidos que chegam pelo WhatsApp, telefone ou balcão em “Novo pedido”.
      </p>
    </div>
  );

  const list =
    shown.length === 0 ? (
      empty
    ) : (
      <table className="w-full text-sm">
        <thead className="bg-muted/40 text-left text-xs text-muted-foreground">
          <tr>
            <th className="px-4 py-2 font-medium">Pedido</th>
            <th className="px-4 py-2 font-medium">Recebimento</th>
            <th className="px-4 py-2 font-medium">Pagamento</th>
            <th className="px-4 py-2 text-right font-medium">Total</th>
            <th className="px-4 py-2 font-medium">Etapa</th>
            <th className="w-10" />
          </tr>
        </thead>
        <tbody className="divide-y">
          {shown.map((o) => {
            const next = nextStatus(o);
            return (
              <tr
                key={o.id}
                className="cursor-pointer hover:bg-muted/40"
                onClick={() => setOpenId(o.id)}
              >
                <td className="px-4 py-3">
                  <p className="font-medium">
                    #{o.number} · {o.customerName}
                  </p>
                  <p className="text-xs text-muted-foreground">
                    {[o.customerPhone, when(o.createdAt)].filter(Boolean).join(" · ")}
                  </p>
                </td>
                <td className="px-4 py-3">
                  <p>{o.fulfillment === "DELIVERY" ? "Entrega" : "Retirada"}</p>
                  {o.address && (
                    <p className="max-w-xs truncate text-xs text-muted-foreground">{o.address}</p>
                  )}
                </td>
                <td className="px-4 py-3">
                  <p>{o.paymentMethod ?? "—"}</p>
                  <p className={cn("text-xs", o.paid ? "text-emerald-600" : "text-amber-600")}>
                    {o.paid ? "Pago" : "A pagar"}
                  </p>
                </td>
                <td className="px-4 py-3 text-right font-medium">{formatMoney(o.total)}</td>
                <td className="px-4 py-3">
                  <StatusBadge status={o.status} />
                </td>
                <td className="px-2 py-3">
                  {canEdit && next && (
                    <Button
                      size="icon"
                      variant="ghost"
                      aria-label={`Mover #${o.number} para ${STATUS_LABEL[next]}`}
                      title={`Mover para ${STATUS_LABEL[next]}`}
                      disabled={status.isPending}
                      onClick={(e) => {
                        e.stopPropagation();
                        advance(o);
                      }}
                    >
                      <ChevronRight className="h-4 w-4" />
                    </Button>
                  )}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    );

  const columns = FLOW.map((s) => ({
    status: s,
    label: s === "NEW" ? "Novos" : s === "DELIVERED" ? "Entregues hoje" : STATUS_LABEL[s],
    cards: found.filter((o) => o.status === s && (s !== "DELIVERED" || isToday(o.statusChangedAt))),
  }));
  const board = (
    <div className="flex gap-3 overflow-x-auto p-3">
      {columns.map((c) => (
        <div key={c.status} className="flex w-64 shrink-0 flex-col rounded-lg bg-muted/40">
          <div className="flex items-center justify-between px-3 py-2">
            <span className="flex items-center gap-2 text-sm font-semibold">
              <span className={cn("h-2 w-2 rounded-full", STATUS_COLOR[c.status])} />
              {c.label}
            </span>
            <span className="rounded bg-background px-1.5 text-xs">{c.cards.length}</span>
          </div>
          <div className="min-h-[18rem] space-y-2 p-2">
            {c.cards.length === 0 && (
              <p className="pt-4 text-center text-sm text-muted-foreground">Nenhum pedido</p>
            )}
            {c.cards.map((o) => {
              const next = nextStatus(o);
              return (
                <div
                  key={o.id}
                  role="button"
                  tabIndex={0}
                  onClick={() => setOpenId(o.id)}
                  onKeyDown={(e) => e.key === "Enter" && setOpenId(o.id)}
                  className="space-y-1 rounded-md border bg-card p-3 text-sm shadow-sm hover:border-primary/50"
                >
                  <div className="flex justify-between gap-2">
                    <span className="font-medium">#{o.number}</span>
                    <span className="text-xs text-muted-foreground">{when(o.createdAt)}</span>
                  </div>
                  <p className="truncate">{o.customerName}</p>
                  <div className="flex justify-between text-xs text-muted-foreground">
                    <span>{o.fulfillment === "DELIVERY" ? "Entrega" : "Retirada"}</span>
                    <span className="font-medium text-foreground">{formatMoney(o.total)}</span>
                  </div>
                  {canEdit && next && (
                    <button
                      type="button"
                      className="w-full rounded border py-1 text-xs hover:bg-muted"
                      disabled={status.isPending}
                      onClick={(e) => {
                        e.stopPropagation();
                        advance(o);
                      }}
                    >
                      Mover para {STATUS_LABEL[next]}
                    </button>
                  )}
                </div>
              );
            })}
          </div>
        </div>
      ))}
    </div>
  );

  return (
    <div className="w-full space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <PageTitle>Pedidos</PageTitle>
          <p className="text-sm text-muted-foreground">
            Pedidos dos seus clientes, do lançamento à entrega
          </p>
          <p className="mt-1 flex flex-wrap gap-x-4 text-sm">
            <span>
              <b>{top.waiting}</b> novos esperando confirmação
            </span>
            <span>
              <b>{top.active}</b> em andamento
            </span>
            <span>
              <b>{top.delivered}</b> entregues em 30 dias
            </span>
            <span>
              <b>{top.cancelled}</b> cancelados em 30 dias
            </span>
          </p>
        </div>
        {canEdit && (
          <Button onClick={() => setCreating(true)}>
            <Plus className="mr-2 h-4 w-4" />
            Novo pedido
          </Button>
        )}
      </div>

      {view === "list" && (
        <div className="flex gap-1 border-b" role="tablist">
          {TABS.map((t) => (
            <button
              key={t.key}
              role="tab"
              aria-selected={tab === t.key}
              onClick={() => setTab(t.key)}
              className={cn(
                "-mb-px flex items-center gap-1.5 border-b-2 px-3 py-2 text-sm",
                tab === t.key
                  ? "border-primary font-medium text-primary"
                  : "border-transparent text-muted-foreground hover:text-foreground",
              )}
            >
              {t.label}
              <span className="rounded bg-muted px-1.5 text-xs">{counts[t.key]}</span>
            </button>
          ))}
        </div>
      )}

      <div className="overflow-hidden rounded-xl border bg-card">
        <div className="flex flex-wrap items-center justify-between gap-2 border-b p-3">
          <div className="relative w-full max-w-xs">
            <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
            <Input
              aria-label="Buscar pedido"
              placeholder="Buscar por número, nome ou telefone"
              className="pl-8"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </div>
          <div className="flex items-center gap-3">
            <span className="text-xs text-muted-foreground">
              {(view === "list" ? shown : found).length} pedidos
            </span>
            <div className="flex rounded-md border p-0.5 text-sm">
              {(["list", "board"] as const).map((v) => (
                <button
                  key={v}
                  type="button"
                  aria-pressed={view === v}
                  onClick={() => setView(v)}
                  className={cn("rounded px-3 py-1", view === v && "bg-muted font-medium")}
                >
                  {v === "list" ? "Lista" : "Quadro"}
                </button>
              ))}
            </div>
          </div>
        </div>
        {orders.isError ? (
          <div className="p-4">
            <ErrorCard message={orders.error?.message ?? ""} onRetry={() => orders.refetch()} />
          </div>
        ) : orders.isLoading ? (
          <Skeleton className="m-4 h-64" />
        ) : view === "list" ? (
          list
        ) : (
          board
        )}
      </div>

      {creating && (
        <NewOrderDialog
          open
          onOpenChange={setCreating}
          products={products.data ?? []}
          pending={create.isPending}
          onSubmit={(body) =>
            create.mutate(body, {
              onSuccess: () => {
                setCreating(false);
                setTab("NEW");
              },
            })
          }
        />
      )}
      <OrderDialog
        key={open?.id}
        order={open}
        canEdit={canEdit}
        pending={status.isPending || paid.isPending}
        onClose={() => setOpenId(null)}
        onStatus={(s, reason) => open && status.mutate({ id: open.id, status: s, reason })}
        onPaid={(v) => open && paid.mutate({ id: open.id, paid: v })}
      />
    </div>
  );
}
