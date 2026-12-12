"use client";

import { useEffect, useState } from "react";
import { Layers, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Switch } from "@/components/ui/switch";
import { Textarea } from "@/components/ui/textarea";
import type { ProductDetails, ProductVariant } from "../types";
import { combinations, parseMoney, splitValues } from "../types";

type Row = {
  id: string | null;
  name: string;
  sku: string;
  price: string;
  stock: string;
  active: boolean;
};
type OptionDraft = { name: string; values: string };

const toRow = (v: ProductVariant): Row => ({
  id: v.id,
  name: v.name,
  sku: v.sku ?? "",
  price: v.price == null ? "" : v.price.toFixed(2).replace(".", ","),
  stock: v.stock == null ? "" : String(v.stock),
  active: v.active,
});

export function VariantsDialog({
  open,
  onOpenChange,
  productName,
  productPrice,
  details,
  saving,
  onSave,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  productName: string;
  productPrice: number | null;
  details: ProductDetails | null;
  saving?: boolean;
  onSave: (details: ProductDetails) => void;
}) {
  const [options, setOptions] = useState<OptionDraft[]>([]);
  const [rows, setRows] = useState<Row[]>([]);

  useEffect(() => {
    if (!open) return;
    setOptions(
      (details?.options ?? []).map((o) => ({ name: o.name, values: o.values.join(", ") })),
    );
    setRows((details?.variants ?? []).map(toRow));
  }, [open, details]);

  /** Monta as linhas das combinações, mantendo o que já foi preenchido. */
  const generate = () => {
    const names = combinations(
      options.map((o) => ({ name: o.name, values: splitValues(o.values) })),
    );
    setRows(
      names.map(
        (name) =>
          rows.find((r) => r.name === name) ?? {
            id: null,
            name,
            sku: "",
            price: "",
            stock: "",
            active: true,
          },
      ),
    );
  };

  const save = () => {
    if (!details) return;
    onSave({
      ...details,
      options: options
        .map((o) => ({ name: o.name.trim(), values: splitValues(o.values) }))
        .filter((o) => o.name && o.values.length > 0),
      variants: rows.map((r) => ({
        id: r.id,
        name: r.name,
        sku: r.sku.trim() || null,
        price: parseMoney(r.price),
        stock: r.stock.trim() === "" ? null : Math.max(0, Math.floor(Number(r.stock) || 0)),
        active: r.active,
      })),
    });
  };

  const update = (index: number, patch: Partial<Row>) =>
    setRows(rows.map((r, i) => (i === index ? { ...r, ...patch } : r)));
  const placeholder = productPrice == null ? "" : productPrice.toFixed(2).replace(".", ",");

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="flex max-h-[90vh] max-w-3xl flex-col gap-0 p-0">
        <div className="flex items-start gap-3 border-b px-5 py-4">
          <span className="flex h-9 w-9 items-center justify-center rounded-lg border">
            <Layers className="h-4 w-4" aria-hidden />
          </span>
          <div>
            <DialogTitle>Variações</DialogTitle>
            <DialogDescription>
              {productName} · tamanho, cor ou qualquer opção, cada uma com estoque e preço próprios
            </DialogDescription>
          </div>
        </div>

        <div className="flex-1 space-y-4 overflow-y-auto p-5">
          <div className="space-y-2">
            <p className="text-sm font-medium">Opções do produto</p>
            {options.map((option, i) => (
              <div key={i} className="flex items-start gap-2">
                <Input
                  className="w-40"
                  maxLength={40}
                  value={option.name}
                  placeholder={i === 0 ? "Ex.: Tamanho" : "Ex.: Cor"}
                  aria-label={`Nome da opção ${i + 1}`}
                  onChange={(e) =>
                    setOptions(
                      options.map((o, j) => (j === i ? { ...o, name: e.target.value } : o)),
                    )
                  }
                />
                <Textarea
                  rows={2}
                  className="flex-1"
                  value={option.values}
                  placeholder={i === 0 ? "P, M, G, GG" : "Azul, Preto"}
                  aria-label={`Valores da opção ${i + 1}`}
                  onChange={(e) =>
                    setOptions(
                      options.map((o, j) => (j === i ? { ...o, values: e.target.value } : o)),
                    )
                  }
                />
                <Button
                  type="button"
                  variant="outline"
                  size="icon"
                  aria-label={`Remover opção ${i + 1}`}
                  onClick={() => setOptions(options.filter((_, j) => j !== i))}
                >
                  <Trash2 className="h-4 w-4" />
                </Button>
              </div>
            ))}
            <div className="flex flex-wrap items-center gap-2">
              {options.length < 2 && (
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => setOptions([...options, { name: "", values: "" }])}
                >
                  {options.length === 0 ? "Adicionar opção" : "Adicionar segunda opção"}
                </Button>
              )}
              {options.length > 0 && (
                <Button type="button" size="sm" onClick={generate}>
                  Gerar combinações
                </Button>
              )}
              <span className="text-xs text-muted-foreground">
                Separe os valores por vírgula. O que você já preencheu é mantido.
              </span>
            </div>
          </div>

          {rows.length === 0 ? (
            <p className="text-sm text-muted-foreground">
              Este produto não tem variações. Adicione uma opção, como Tamanho, para vender P, M e G
              com estoque separado.
            </p>
          ) : (
            <div className="space-y-2">
              <p className="text-sm font-medium">Combinações · {rows.length}</p>
              <div className="overflow-x-auto rounded-lg border">
                <table className="w-full text-sm">
                  <thead className="bg-muted/40 text-xs text-muted-foreground">
                    <tr>
                      <th className="px-3 py-2 text-left font-medium">Variação</th>
                      <th className="px-2 py-2 text-left font-medium">SKU</th>
                      <th className="px-2 py-2 text-left font-medium">Preço (R$)</th>
                      <th className="px-2 py-2 text-left font-medium">Estoque</th>
                      <th className="px-2 py-2 text-left font-medium">Ativa</th>
                      <th />
                    </tr>
                  </thead>
                  <tbody>
                    {rows.map((row, i) => (
                      <tr key={row.name} className="border-t">
                        <td className="px-3 py-1.5 font-medium">{row.name}</td>
                        <td className="px-2 py-1.5">
                          <Input
                            maxLength={64}
                            value={row.sku}
                            aria-label={`SKU de ${row.name}`}
                            onChange={(e) => update(i, { sku: e.target.value })}
                          />
                        </td>
                        <td className="px-2 py-1.5">
                          <Input
                            inputMode="decimal"
                            value={row.price}
                            placeholder={placeholder}
                            aria-label={`Preço de ${row.name}`}
                            onChange={(e) => update(i, { price: e.target.value })}
                          />
                        </td>
                        <td className="px-2 py-1.5">
                          <Input
                            type="number"
                            min={0}
                            value={row.stock}
                            placeholder="Ilimitado"
                            aria-label={`Estoque de ${row.name}`}
                            onChange={(e) => update(i, { stock: e.target.value })}
                          />
                        </td>
                        <td className="px-2 py-1.5">
                          <Switch
                            checked={row.active}
                            aria-label={`${row.name} ativa`}
                            onCheckedChange={(active) => update(i, { active })}
                          />
                        </td>
                        <td className="px-2 py-1.5">
                          <Button
                            type="button"
                            variant="ghost"
                            size="icon"
                            aria-label={`Remover ${row.name}`}
                            onClick={() => setRows(rows.filter((_, j) => j !== i))}
                          >
                            <Trash2 className="h-4 w-4" />
                          </Button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <p className="text-xs text-muted-foreground">
                Preço vazio usa o preço do produto. Estoque vazio é ilimitado.
              </p>
            </div>
          )}
        </div>

        <div className="flex justify-end gap-2 border-t px-5 py-3">
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            Cancelar
          </Button>
          <Button type="button" disabled={saving || !details} onClick={save}>
            Salvar variações
          </Button>
        </div>
      </DialogContent>
    </Dialog>
  );
}
