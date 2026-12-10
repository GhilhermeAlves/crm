"use client";

import { useState } from "react";
import { Trash2 } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { useCatalogLookup } from "@/features/masterdata/catalog/hooks/useCatalog";
import { useChangeItem } from "../../hooks/useDetails";
import { formatCurrency } from "../../schemas/pipeline.schema";
import type { OpportunityDetails, OpportunityItem } from "../../types/pipeline.types";

type Props = { companyId: string | null; details: OpportunityDetails; canEdit: boolean };

/** Produtos e serviços, com o preço do dia em que entraram. */
export function ItemsTab({ companyId, details, canEdit }: Props) {
  const { items, opportunity } = details;
  const change = useChangeItem(companyId, opportunity.id);
  const total = items.reduce((sum, item) => sum + item.total, 0);
  return (
    <div className="space-y-4">
      {items.length === 0 ? (
        <p className="text-sm text-muted-foreground">{t("funnel.items.empty")}</p>
      ) : (
        <ul className="divide-y rounded-md border">
          {items.map((item) => (
            <ItemRow
              // Refaz a linha quando o servidor confirma outro valor.
              key={`${item.id}-${item.quantity}-${item.unitPrice}`}
              item={item}
              canEdit={canEdit}
              disabled={change.isPending}
              onSave={(quantity, unitPrice) =>
                change.mutate({ type: "update", id: item.id, quantity, unitPrice })
              }
              onRemove={() => change.mutate({ type: "remove", id: item.id })}
            />
          ))}
          <li className="flex justify-between p-3 text-sm font-semibold">
            <span>{t("funnel.items.total")}</span>
            <span>{formatCurrency(total)}</span>
          </li>
        </ul>
      )}
      {canEdit && <AddItem companyId={companyId} change={change} />}
    </div>
  );
}

function ItemRow({
  item,
  canEdit,
  disabled,
  onSave,
  onRemove,
}: {
  item: OpportunityItem;
  canEdit: boolean;
  disabled: boolean;
  onSave: (quantity: number, unitPrice: number) => void;
  onRemove: () => void;
}) {
  const [quantity, setQuantity] = useState(String(item.quantity));
  const [price, setPrice] = useState(String(item.unitPrice));
  const changed = Number(quantity) !== item.quantity || Number(price) !== item.unitPrice;
  if (!canEdit) {
    return (
      <li className="flex justify-between gap-2 p-3 text-sm">
        <span>{`${item.quantity.toLocaleString("pt-BR")} × ${item.name}`}</span>
        <span>{formatCurrency(item.total)}</span>
      </li>
    );
  }
  return (
    <li>
      <form
        className="flex flex-wrap items-center gap-2 p-3 text-sm"
        onSubmit={(e) => {
          e.preventDefault();
          onSave(Number(quantity), Number(price));
        }}
      >
        <span className="min-w-32 flex-1">{item.name}</span>
        <Input
          type="number"
          required
          min={0.01}
          max={999999}
          step={0.01}
          className="h-8 w-20"
          aria-label={t("funnel.items.quantityOf", { name: item.name })}
          value={quantity}
          onChange={(e) => setQuantity(e.target.value)}
        />
        <Input
          type="number"
          required
          min={0}
          step={0.01}
          className="h-8 w-28"
          aria-label={t("funnel.items.priceOf", { name: item.name })}
          value={price}
          onChange={(e) => setPrice(e.target.value)}
        />
        <span className="w-28 text-right">{formatCurrency(item.total)}</span>
        {changed && (
          <Button type="submit" size="sm" variant="outline" className="h-8" disabled={disabled}>
            {t("common.save")}
          </Button>
        )}
        <Button
          type="button"
          variant="ghost"
          size="icon"
          className="h-8 w-8"
          disabled={disabled}
          aria-label={t("funnel.items.remove", { name: item.name })}
          onClick={onRemove}
        >
          <Trash2 className="h-4 w-4" />
        </Button>
      </form>
    </li>
  );
}

function AddItem({
  companyId,
  change,
}: {
  companyId: string | null;
  change: ReturnType<typeof useChangeItem>;
}) {
  const { data: catalog = [] } = useCatalogLookup(companyId, { active: true });
  const [catalogItemId, setCatalogItemId] = useState("");
  const [quantity, setQuantity] = useState("1");
  const [price, setPrice] = useState("");
  return (
    <form
      className="grid items-end gap-2 sm:grid-cols-[1fr_6rem_8rem_auto]"
      onSubmit={(e) => {
        e.preventDefault();
        change.mutate(
          {
            type: "add",
            catalogItemId,
            quantity: Number(quantity),
            unitPrice: price === "" ? undefined : Number(price),
          },
          {
            onSuccess: () => {
              setCatalogItemId("");
              setQuantity("1");
              setPrice("");
            },
          },
        );
      }}
    >
      <div className="space-y-1">
        <Label htmlFor="item-catalog">{t("funnel.items.product")}</Label>
        <select
          id="item-catalog"
          required
          className="h-10 w-full rounded-md border border-input bg-background px-3 text-sm"
          value={catalogItemId}
          onChange={(e) => {
            const item = catalog.find((c) => c.id === e.target.value);
            setCatalogItemId(e.target.value);
            setPrice(item?.price == null ? "" : String(item.price));
          }}
        >
          <option value="">{t("funnel.items.choose")}</option>
          {catalog.map((item) => (
            <option key={item.id} value={item.id}>
              {item.name}
            </option>
          ))}
        </select>
      </div>
      <div className="space-y-1">
        <Label htmlFor="item-quantity">{t("funnel.items.quantity")}</Label>
        <Input
          id="item-quantity"
          type="number"
          required
          min={0.01}
          max={999999}
          step={0.01}
          value={quantity}
          onChange={(e) => setQuantity(e.target.value)}
        />
      </div>
      <div className="space-y-1">
        <Label htmlFor="item-price">{t("funnel.items.price")}</Label>
        <Input
          id="item-price"
          type="number"
          required
          min={0}
          step={0.01}
          value={price}
          onChange={(e) => setPrice(e.target.value)}
        />
      </div>
      <Button type="submit" variant="outline" disabled={change.isPending}>
        {t("funnel.items.add")}
      </Button>
    </form>
  );
}
