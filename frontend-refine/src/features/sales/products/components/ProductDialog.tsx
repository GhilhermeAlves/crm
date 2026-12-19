"use client";

import { useEffect, useMemo, useRef, useState, type FormEvent, type ReactNode } from "react";
import { ImageIcon, Layers, Plus, ShoppingBag, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Switch } from "@/components/ui/switch";
import { Textarea } from "@/components/ui/textarea";
import type { CatalogItem } from "@/features/masterdata/catalog/types/catalog.types";
import { cn } from "@/lib/utils";
import { useProductPhoto, type ProductForm } from "../hooks/useProducts";
import type { ProductDetails } from "../types";
import { parseMoney } from "../types";

const MAX_PHOTO = 5 * 1024 * 1024;

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  companyId: string | null;
  /** Nulo = novo produto. */
  item: CatalogItem | null;
  details: ProductDetails | null;
  categories: string[];
  saving?: boolean;
  /** {@code thenVariants}: depois de salvar, abrir as variações. */
  onSubmit: (form: ProductForm, thenVariants: boolean) => void;
};

const blank = (item: CatalogItem | null, details: ProductDetails | null) => ({
  name: item?.name ?? "",
  description: item?.description ?? "",
  category: item?.category ?? "",
  price: item?.price != null ? item.price.toFixed(2).replace(".", ",") : "",
  sku: item?.sku ?? "",
  barcode: details?.barcode ?? "",
  trackStock: details?.trackStock ?? false,
  quantity: String(item?.quantity ?? 0),
  showInStore: details?.showInStore ?? true,
});

export function ProductDialog({
  open,
  onOpenChange,
  companyId,
  item,
  details,
  categories,
  saving,
  onSubmit,
}: Props) {
  const [form, setForm] = useState(() => blank(item, details));
  const [photo, setPhoto] = useState<File | null | undefined>(undefined);
  const [photoError, setPhotoError] = useState<string | null>(null);
  const [newCategory, setNewCategory] = useState<string | null>(null);
  const [extraCategories, setExtraCategories] = useState<string[]>([]);
  const fileRef = useRef<HTMLInputElement>(null);
  const { data: savedPhoto } = useProductPhoto(
    companyId,
    photo === undefined ? (details?.photoId ?? null) : null,
  );
  const preview = useMemo(() => (photo ? URL.createObjectURL(photo) : null), [photo]);
  const hasVariants = (details?.variants.length ?? 0) > 0;

  useEffect(() => {
    if (open) {
      setForm(blank(item, details));
      setPhoto(undefined);
      setPhotoError(null);
      setNewCategory(null);
    }
  }, [open, item, details]);

  const allCategories = Array.from(new Set([...categories, ...extraCategories, form.category]))
    .filter(Boolean)
    .sort((a, b) => a.localeCompare(b, "pt-BR"));

  const pick = (file: File | undefined) => {
    if (!file) return;
    if (!/^image\/(png|jpe?g)$/.test(file.type)) return setPhotoError("Envie JPG ou PNG.");
    if (file.size > MAX_PHOTO) return setPhotoError("A foto passa de 5 MB.");
    setPhotoError(null);
    setPhoto(file);
  };

  const submit = (thenVariants: boolean) => (e?: FormEvent) => {
    e?.preventDefault();
    if (!form.name.trim()) return;
    onSubmit(
      {
        name: form.name,
        description: form.description,
        category: form.category,
        price: parseMoney(form.price),
        sku: form.sku,
        barcode: form.barcode,
        trackStock: form.trackStock,
        quantity: Math.max(0, Math.floor(Number(form.quantity) || 0)),
        showInStore: form.showInStore,
        photo,
      },
      thenVariants,
    );
  };

  const shown = preview ?? (photo === null ? null : savedPhoto);

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="flex max-h-[92vh] max-w-3xl flex-col gap-0 p-0">
        <div className="flex items-start gap-3 border-b px-5 py-4">
          <span className="flex h-9 w-9 items-center justify-center rounded-lg border">
            <ShoppingBag className="h-4 w-4" aria-hidden />
          </span>
          <div>
            <DialogTitle>{item ? "Editar produto" : "Novo produto"}</DialogTitle>
            <DialogDescription>
              O que o cliente vê na vitrine e quando você envia o produto na conversa
            </DialogDescription>
          </div>
        </div>

        <form
          id="product-form"
          onSubmit={submit(false)}
          className="grid flex-1 gap-4 overflow-y-auto p-5 md:grid-cols-[11rem_1fr]"
        >
          <div className="space-y-2">
            <button
              type="button"
              onClick={() => fileRef.current?.click()}
              onDragOver={(e) => e.preventDefault()}
              onDrop={(e) => {
                e.preventDefault();
                pick(e.dataTransfer.files[0]);
              }}
              aria-label="Adicionar foto"
              className="flex aspect-square w-full flex-col items-center justify-center gap-1 overflow-hidden rounded-lg border border-dashed p-3 text-center text-xs text-muted-foreground hover:bg-muted/40"
            >
              {shown ? (
                // eslint-disable-next-line @next/next/no-img-element
                <img src={shown} alt="" className="h-full w-full rounded object-cover" />
              ) : (
                <>
                  <ImageIcon className="h-6 w-6" aria-hidden />
                  <span className="font-medium text-foreground">Adicionar foto</span>
                  <span>JPG ou PNG, até 5 MB. Arraste ou clique.</span>
                </>
              )}
            </button>
            <input
              ref={fileRef}
              type="file"
              accept="image/png,image/jpeg"
              className="hidden"
              data-testid="product-photo-input"
              onChange={(e) => pick(e.target.files?.[0])}
            />
            {shown && (
              <Button
                type="button"
                variant="ghost"
                size="sm"
                className="w-full"
                onClick={() => setPhoto(null)}
              >
                <X className="mr-1 h-3.5 w-3.5" /> Tirar foto
              </Button>
            )}
            {photoError && <p className="text-xs text-destructive">{photoError}</p>}
            <p className="text-xs text-muted-foreground">
              Foto quadrada, com o produto bem à vista, vende mais.
            </p>
          </div>

          <div className="space-y-3">
            <Section title="Informações">
              <Field label="Nome">
                <Input
                  autoFocus
                  required
                  maxLength={160}
                  value={form.name}
                  placeholder="Ex.: Camiseta básica"
                  aria-label="Nome"
                  onChange={(e) => setForm({ ...form, name: e.target.value })}
                />
              </Field>
              <Field label="Descrição" optional>
                <Textarea
                  rows={3}
                  maxLength={4000}
                  value={form.description}
                  placeholder="Material, medidas, o que vem junto…"
                  aria-label="Descrição"
                  onChange={(e) => setForm({ ...form, description: e.target.value })}
                />
              </Field>
              <Field label="Categoria" optional>
                <select
                  aria-label="Categoria"
                  value={form.category}
                  onChange={(e) => setForm({ ...form, category: e.target.value })}
                  className="h-9 w-full rounded-md border bg-background px-3 text-sm"
                >
                  <option value="">Sem categoria</option>
                  {allCategories.map((c) => (
                    <option key={c} value={c}>
                      {c}
                    </option>
                  ))}
                </select>
                {newCategory === null ? (
                  <button
                    type="button"
                    className="mt-1 inline-flex items-center gap-1 text-xs font-medium text-primary"
                    onClick={() => setNewCategory("")}
                  >
                    <Plus className="h-3 w-3" /> Nova categoria
                  </button>
                ) : (
                  <div className="mt-2 flex gap-2">
                    <Input
                      autoFocus
                      maxLength={80}
                      value={newCategory}
                      placeholder="Ex.: Planos"
                      aria-label="Nova categoria"
                      onChange={(e) => setNewCategory(e.target.value)}
                    />
                    <Button
                      type="button"
                      variant="outline"
                      disabled={!newCategory.trim()}
                      onClick={() => {
                        const name = newCategory.trim();
                        setExtraCategories([...extraCategories, name]);
                        setForm({ ...form, category: name });
                        setNewCategory(null);
                      }}
                    >
                      Criar
                    </Button>
                    <Button type="button" variant="ghost" onClick={() => setNewCategory(null)}>
                      Cancelar
                    </Button>
                  </div>
                )}
              </Field>
            </Section>

            <Section title="Preço e estoque">
              <div className="grid gap-3 sm:grid-cols-2">
                <Field label="Preço">
                  <div className="flex">
                    <span className="flex items-center rounded-l-md border border-r-0 bg-muted px-2 text-xs text-muted-foreground">
                      R$
                    </span>
                    <Input
                      inputMode="decimal"
                      className="rounded-l-none"
                      value={form.price}
                      placeholder="0,00"
                      aria-label="Preço"
                      onChange={(e) => setForm({ ...form, price: e.target.value })}
                    />
                  </div>
                </Field>
                <Field label="Código do produto" optional>
                  <Input
                    maxLength={64}
                    value={form.sku}
                    placeholder="Ex.: CAM-001"
                    aria-label="Código do produto"
                    onChange={(e) => setForm({ ...form, sku: e.target.value })}
                  />
                </Field>
              </div>
              <Field label="Código de barras" optional>
                <Input
                  maxLength={32}
                  value={form.barcode}
                  placeholder="Digite ou use o leitor"
                  aria-label="Código de barras"
                  onChange={(e) => setForm({ ...form, barcode: e.target.value })}
                />
              </Field>
              <div className="space-y-2 rounded-lg bg-muted/40 p-3">
                <label className="flex items-center justify-between gap-3">
                  <span>
                    <span className="block text-sm font-medium">Controlar estoque</span>
                    <span className="block text-xs text-muted-foreground">
                      {hasVariants
                        ? "Com variações, o estoque fica em cada variação."
                        : form.trackStock
                          ? "As vendas descontam daqui."
                          : "Desligado: vende sem limite."}
                    </span>
                  </span>
                  <Switch
                    aria-label="Controlar estoque"
                    checked={form.trackStock}
                    onCheckedChange={(trackStock) => setForm({ ...form, trackStock })}
                  />
                </label>
                {form.trackStock && !hasVariants && (
                  <label className="flex items-center gap-3 text-sm">
                    Quantidade em estoque
                    <Input
                      type="number"
                      min={0}
                      className="w-28"
                      value={form.quantity}
                      aria-label="Quantidade em estoque"
                      onChange={(e) => setForm({ ...form, quantity: e.target.value })}
                    />
                  </label>
                )}
              </div>
            </Section>

            <Section title="Variações">
              <p className="text-xs text-muted-foreground">
                {hasVariants
                  ? `${details?.variants.length} variações cadastradas.`
                  : "Para vender o mesmo produto em tamanhos ou cores, cada um com estoque e preço próprios."}
              </p>
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={saving}
                onClick={() => submit(true)()}
              >
                <Layers className="mr-1.5 h-3.5 w-3.5" />
                {item
                  ? hasVariants
                    ? "Editar variações"
                    : "Adicionar variações"
                  : "Salvar e cadastrar variações"}
              </Button>
            </Section>

            <Section title="Na vitrine">
              <label className="flex items-center justify-between gap-3">
                <span>
                  <span className="block text-sm font-medium">Mostrar na vitrine</span>
                  <span className="block text-xs text-muted-foreground">
                    O cliente vê e pode pedir.
                  </span>
                </span>
                <Switch
                  aria-label="Mostrar na vitrine"
                  checked={form.showInStore}
                  onCheckedChange={(showInStore) => setForm({ ...form, showInStore })}
                />
              </label>
            </Section>
          </div>
        </form>

        <div className="flex justify-end gap-2 border-t px-5 py-3">
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            Cancelar
          </Button>
          <Button type="submit" form="product-form" disabled={saving || !form.name.trim()}>
            {item ? "Salvar" : "Criar produto"}
          </Button>
        </div>
      </DialogContent>
    </Dialog>
  );
}

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="space-y-3 rounded-xl border p-4">
      <h3 className="text-sm font-semibold">{title}</h3>
      {children}
    </section>
  );
}

function Field({
  label,
  optional,
  children,
}: {
  label: string;
  optional?: boolean;
  children: ReactNode;
}) {
  return (
    <div className={cn("space-y-1 text-sm")}>
      <span className="font-medium">
        {label}
        {optional && <span className="font-normal text-muted-foreground"> (opcional)</span>}
      </span>
      {children}
    </div>
  );
}
