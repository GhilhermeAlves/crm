"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { formatMoney } from "@/features/sales/products/types";
import { STATUS_LABEL, nextStatus, type Order, type OrderStatus } from "../types";
import { StatusBadge, when } from "./OrderParts";

type Props = {
  order: Order | null;
  canEdit: boolean;
  pending?: boolean;
  onClose: () => void;
  onStatus: (status: OrderStatus, reason?: string) => void;
  onPaid: (paid: boolean) => void;
};

/** Detalhe do pedido: itens, recebimento, pagamento e mudança de etapa. */
export function OrderDialog({ order, canEdit, pending, onClose, onStatus, onPaid }: Props) {
  const [cancelling, setCancelling] = useState(false);
  const [reason, setReason] = useState("");
  if (!order) return null;
  const next = nextStatus(order);
  const closed = order.status === "DELIVERED" || order.status === "CANCELLED";

  return (
    <Dialog
      open
      onOpenChange={(open) => {
        if (!open) {
          setCancelling(false);
          onClose();
        }
      }}
    >
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            Pedido #{order.number}
            <StatusBadge status={order.status} />
          </DialogTitle>
        </DialogHeader>
        <div className="space-y-4 text-sm">
          <div>
            <p className="font-medium">{order.customerName}</p>
            {order.customerPhone && <p className="text-muted-foreground">{order.customerPhone}</p>}
            <p className="text-xs text-muted-foreground">Feito {when(order.createdAt)}</p>
          </div>
          <ul className="divide-y rounded-lg border">
            {order.items.map((i) => (
              <li key={i.id} className="flex justify-between gap-2 px-3 py-2">
                <span>
                  {Number(i.quantity).toLocaleString("pt-BR")} × {i.name}
                </span>
                <span>{formatMoney(i.quantity * i.unitPrice)}</span>
              </li>
            ))}
            {order.fulfillment === "DELIVERY" && (
              <li className="flex justify-between px-3 py-2 text-muted-foreground">
                <span>Entrega</span>
                <span>{formatMoney(order.deliveryFee)}</span>
              </li>
            )}
            <li className="flex justify-between px-3 py-2 font-semibold">
              <span>Total</span>
              <span>{formatMoney(order.total)}</span>
            </li>
          </ul>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <p className="text-xs text-muted-foreground">Recebimento</p>
              <p>{order.fulfillment === "DELIVERY" ? "Entrega" : "Retirada"}</p>
              {order.address && <p className="text-muted-foreground">{order.address}</p>}
            </div>
            <div>
              <p className="text-xs text-muted-foreground">Pagamento</p>
              <p>{order.paymentMethod ?? "—"}</p>
              <p className={order.paid ? "text-emerald-600" : "text-amber-600"}>
                {order.paid ? "Pago" : "A pagar"}
              </p>
            </div>
          </div>
          {order.notes && <p className="rounded-md bg-muted/50 p-2">{order.notes}</p>}
          {order.cancelReason && (
            <p className="text-destructive">Motivo do cancelamento: {order.cancelReason}</p>
          )}

          {canEdit && cancelling && (
            <div className="space-y-2 rounded-lg border border-destructive/40 p-3">
              <Input
                aria-label="Motivo do cancelamento"
                placeholder="Motivo (opcional)"
                value={reason}
                maxLength={300}
                onChange={(e) => setReason(e.target.value)}
              />
              <div className="flex justify-end gap-2">
                <Button size="sm" variant="outline" onClick={() => setCancelling(false)}>
                  Voltar
                </Button>
                <Button
                  size="sm"
                  variant="destructive"
                  disabled={pending}
                  onClick={() => {
                    onStatus("CANCELLED", reason);
                    setCancelling(false);
                  }}
                >
                  Cancelar pedido
                </Button>
              </div>
            </div>
          )}

          {canEdit && !cancelling && (
            <div className="flex flex-wrap justify-end gap-2 border-t pt-3">
              {order.status !== "CANCELLED" && (
                <Button
                  size="sm"
                  variant="outline"
                  disabled={pending}
                  onClick={() => onPaid(!order.paid)}
                >
                  {order.paid ? "Marcar como a pagar" : "Marcar como pago"}
                </Button>
              )}
              {!closed && (
                <Button size="sm" variant="outline" onClick={() => setCancelling(true)}>
                  Cancelar
                </Button>
              )}
              {next && (
                <Button size="sm" disabled={pending} onClick={() => onStatus(next)}>
                  Mover para {STATUS_LABEL[next]}
                </Button>
              )}
            </div>
          )}
        </div>
      </DialogContent>
    </Dialog>
  );
}
