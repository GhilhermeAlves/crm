"use client";

import { useState } from "react";
import { Plus, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import type { CatalogItem } from "@/features/masterdata/catalog/types/catalog.types";
import { formatMoney, parseMoney } from "@/features/sales/products/types";
import { cn } from "@/lib/utils";
import { PAYMENT_METHODS, type Fulfillment, type OrderRequest } from "../types";

type Line = { key: number; itemId: string | null; name: string; quantity: string; price: string };

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  products: CatalogItem[];
  pending?: boolean;
  onSubmit: (body: OrderRequest) => void;
};

const emptyLine = (key: number): Line => ({
  key,
  itemId: null,
  name: "",
  quantity: "1",
  price: "",
});

/** Lançar pedido feito por WhatsApp, telefone ou balcão. */
export function NewOrderDialog({ open, onOpenChange, products, pending, onSubmit }: Props) {
  const [name, setName] = useState("");
  const [phone, setPhone] = useState("");
  const [fulfillment, setFulfillment] = useState<Fulfillment>("DELIVERY");
  const [address, setAddress] = useState("");
  const [fee, setFee] = useState("");
  const [payment, setPayment] = useState("PIX");
  const [paid, setPaid] = useState(false);
  const [notes, setNotes] = useState("");
  const [lines, setLines] = useState<Line[]>([emptyLine(0)]);
  const [error, setError] = useState<string | null>(null);

  const active = products.filter((p) => p.active);
  const lineTotal = (l: Line) =>
    (parseMoney(l.price) ?? 0) * (Number(l.quantity.replace(",", ".")) || 0);
  const subtotal = lines.reduce((s, l) => s + lineTotal(l), 0);
  const feeValue = fulfillment === "DELIVERY" ? (parseMoney(fee) ?? 0) : 0;
  const change = (key: number, patch: Partial<Line>) =>
    setLines(lines.map((l) => (l.key === key ? { ...l, ...patch } : l)));

  const submit = () => {
    const items = lines
      .filter((l) => l.name.trim())
      .map((l) => ({
        itemId: l.itemId,
        name: l.name.trim(),
        quantity: Number(l.quantity.replace(",", ".")),
        unitPrice: parseMoney(l.price) ?? NaN,
      }));
    if (!name.trim()) return setError("Informe o nome do cliente.");
    if (items.length === 0) return setError("Adicione ao menos um item.");
    if (items.some((i) => !(i.quantity > 0) || Number.isNaN(i.unitPrice)))
      return setError("Confira a quantidade e o preço de cada item.");
    if (fulfillment === "DELIVERY" && !address.trim())
      return setError("Informe o endereço de entrega.");
    setError(null);
    onSubmit({
      customerName: name.trim(),
      customerPhone: phone.trim() || null,
      fulfillment,
      address: fulfillment === "DELIVERY" ? address.trim() : null,
      paymentMethod: payment || null,
      paid,
      deliveryFee: fulfillment === "DELIVERY" ? (parseMoney(fee) ?? 0) : null,
      notes: notes.trim() || null,
      items,
    });
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[90vh] max-w-2xl overflow-y-auto">
        <DialogHeader>
          <DialogTitle>Novo pedido</DialogTitle>
        </DialogHeader>
        <div className="space-y-5">
          <section className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1">
              <Label htmlFor="order-name">Cliente</Label>
              <Input
                id="order-name"
                value={name}
                maxLength={150}
                onChange={(e) => setName(e.target.value)}
              />
            </div>
            <div className="space-y-1">
              <Label htmlFor="order-phone">Telefone</Label>
              <Input
                id="order-phone"
                value={phone}
                maxLength={30}
                onChange={(e) => setPhone(e.target.value)}
              />
            </div>
          </section>

          <section className="space-y-2">
            <p className="text-sm font-medium">Itens</p>
            <datalist id="order-products">
              {active.map((p) => (
                <option key={p.id} value={p.name} />
              ))}
            </datalist>
            {lines.map((l, i) => (
              <div
                key={l.key}
                className="grid grid-cols-[1fr_4.5rem_6.5rem_2.25rem] items-center gap-2"
              >
                <Input
                  aria-label={`Item ${i + 1}`}
                  placeholder="Produto"
                  list="order-products"
                  value={l.name}
                  onChange={(e) => {
                    const product = active.find((p) => p.name === e.target.value);
                    change(l.key, {
                      name: e.target.value,
                      itemId: product?.id ?? null,
                      ...(product && product.price != null && !l.price
                        ? { price: product.price.toFixed(2).replace(".", ",") }
                        : {}),
                    });
                  }}
                />
                <Input
                  aria-label={`Quantidade ${i + 1}`}
                  inputMode="decimal"
                  value={l.quantity}
                  onChange={(e) => change(l.key, { quantity: e.target.value })}
                />
                <Input
                  aria-label={`Preço ${i + 1}`}
                  placeholder="R$"
                  inputMode="decimal"
                  value={l.price}
                  onChange={(e) => change(l.key, { price: e.target.value })}
                />
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  aria-label="Tirar item"
                  disabled={lines.length === 1}
                  onClick={() => setLines(lines.filter((x) => x.key !== l.key))}
                >
                  <Trash2 className="h-4 w-4" />
                </Button>
              </div>
            ))}
            <button
              type="button"
              className="inline-flex items-center gap-1 text-sm font-medium text-primary hover:underline"
              onClick={() =>
                setLines([...lines, emptyLine(Math.max(...lines.map((x) => x.key)) + 1)])
              }
            >
              <Plus className="h-4 w-4" /> outro item
            </button>
          </section>

          <section className="space-y-2">
            <p className="text-sm font-medium">Recebimento</p>
            <div className="flex gap-2">
              {(["DELIVERY", "PICKUP"] as const).map((f) => (
                <button
                  key={f}
                  type="button"
                  aria-pressed={fulfillment === f}
                  onClick={() => setFulfillment(f)}
                  className={cn(
                    "rounded-full border px-3 py-1 text-sm",
                    fulfillment === f && "border-primary bg-primary/10 text-primary",
                  )}
                >
                  {f === "DELIVERY" ? "Entrega" : "Retirada"}
                </button>
              ))}
            </div>
            {fulfillment === "DELIVERY" && (
              <div className="grid gap-3 sm:grid-cols-[1fr_8rem]">
                <Input
                  aria-label="Endereço de entrega"
                  placeholder="Rua, número, bairro"
                  value={address}
                  maxLength={500}
                  onChange={(e) => setAddress(e.target.value)}
                />
                <Input
                  aria-label="Taxa de entrega"
                  placeholder="Taxa R$"
                  inputMode="decimal"
                  value={fee}
                  onChange={(e) => setFee(e.target.value)}
                />
              </div>
            )}
          </section>

          <section className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1">
              <Label htmlFor="order-payment">Pagamento</Label>
              <select
                id="order-payment"
                className="h-9 w-full rounded-md border bg-background px-3 text-sm"
                value={payment}
                onChange={(e) => setPayment(e.target.value)}
              >
                {PAYMENT_METHODS.map((m) => (
                  <option key={m}>{m}</option>
                ))}
              </select>
            </div>
            <label className="flex items-center gap-2 self-end pb-2 text-sm">
              <Checkbox checked={paid} onCheckedChange={(v) => setPaid(v === true)} />
              Já está pago
            </label>
          </section>

          <Textarea
            aria-label="Observações"
            placeholder="Observações (opcional)"
            rows={2}
            maxLength={1000}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
          />

          <div className="space-y-1 rounded-lg bg-muted/50 p-3 text-sm">
            <div className="flex justify-between">
              <span>Itens</span>
              <span>{formatMoney(subtotal)}</span>
            </div>
            {fulfillment === "DELIVERY" && (
              <div className="flex justify-between">
                <span>Entrega</span>
                <span>{formatMoney(feeValue)}</span>
              </div>
            )}
            <div className="flex justify-between font-semibold">
              <span>Total</span>
              <span data-testid="order-total">{formatMoney(subtotal + feeValue)}</span>
            </div>
          </div>
          {error && <p className="text-sm text-destructive">{error}</p>}
        </div>
        <DialogFooter>
          <Button variant="outline" onClick={() => onOpenChange(false)}>
            Cancelar
          </Button>
          <Button disabled={pending} onClick={submit}>
            Lançar pedido
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
