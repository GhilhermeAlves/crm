"use client";

import { useMemo, useState } from "react";
import { Plus, Search, Upload } from "lucide-react";
import { toast } from "sonner";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { ErrorCard } from "@/components/common/ErrorCard";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import type { CatalogItem } from "@/features/masterdata/catalog/types/catalog.types";
import { ImportProductsDialog } from "@/features/sales/products/components/ImportProductsDialog";
import { ProductDialog } from "@/features/sales/products/components/ProductDialog";
import { ProductPhoto } from "@/features/sales/products/components/ProductPhoto";
import { VariantsDialog } from "@/features/sales/products/components/VariantsDialog";
import {
  useDeleteProduct,
  useImportProducts,
  useProductDetails,
  useProducts,
  useSaveProduct,
  useSaveProductDetails,
  type ProductForm,
} from "@/features/sales/products/hooks/useProducts";
import { apiMessage } from "@/features/sales/products/services/products.service";
import {
  emptyDetails,
  formatMoney,
  type ProductDetails,
  type ProductImportResult,
} from "@/features/sales/products/types";

export default function ProductsPage() {
  const { user } = useAuth();
  const companyId = user?.companyId ?? null;
  const { can } = useAuthorization();
  const canManage = can("catalog:manage");

  const products = useProducts(companyId);
  const detailsQuery = useProductDetails(companyId);
  const saveProduct = useSaveProduct(companyId);
  const saveDetails = useSaveProductDetails(companyId);
  const deleteProduct = useDeleteProduct(companyId);
  const importProducts = useImportProducts(companyId);

  const [search, setSearch] = useState("");
  const [editing, setEditing] = useState<CatalogItem | null | undefined>(undefined);
  const [variantsOf, setVariantsOf] = useState<{
    item: CatalogItem;
    details: ProductDetails;
  } | null>(null);
  const [deleting, setDeleting] = useState<CatalogItem | null>(null);
  const [importOpen, setImportOpen] = useState(false);
  const [importResult, setImportResult] = useState<ProductImportResult | null>(null);
  const [importError, setImportError] = useState<string | null>(null);

  const items = useMemo(() => products.data ?? [], [products.data]);
  const detailsById = useMemo(
    () => new Map((detailsQuery.data ?? []).map((d) => [d.itemId, d])),
    [detailsQuery.data],
  );
  const detailsOf = (item: CatalogItem): ProductDetails =>
    detailsById.get(item.id) ?? emptyDetails(item.id);
  const categories = Array.from(
    new Set(items.map((i) => i.category).filter((c): c is NonNullable<typeof c> => !!c)),
  ).map(String);

  const q = search.trim().toLowerCase();
  const shown = items
    .filter(
      (i) =>
        !q ||
        i.name.toLowerCase().includes(q) ||
        (i.sku ?? "").toLowerCase().includes(q) ||
        (detailsById.get(i.id)?.barcode ?? "").includes(q),
    )
    .sort((a, b) => a.name.localeCompare(b.name, "pt-BR"));
  const active = items.filter((i) => i.active).length;
  const missing = items.filter(
    (i) => i.active && (!detailsById.get(i.id)?.photoId || !i.description),
  );

  const submit = (form: ProductForm, thenVariants: boolean) => {
    const item = editing ?? null;
    saveProduct.mutate(
      { item, details: item ? detailsOf(item) : null, form },
      {
        onSuccess: ({ item: saved, details }) => {
          toast.success("Produto salvo");
          setEditing(undefined);
          if (thenVariants) setVariantsOf({ item: saved, details });
        },
        onError: (err) => toast.error(apiMessage(err, "Não foi possível salvar o produto.")),
      },
    );
  };

  if (products.error) {
    return (
      <ErrorCard
        title="Erro ao carregar os produtos"
        message="Tente de novo em instantes."
        onRetry={() => products.refetch()}
      />
    );
  }

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold">Produtos</h1>
        <p className="text-sm text-muted-foreground">
          O que a empresa vende. O Léo usa esta lista para responder preço e sugerir oferta.
        </p>
      </div>

      {!products.isLoading && items.length === 0 ? (
        <div className="flex flex-col items-center gap-2 rounded-xl border px-6 py-14 text-center">
          <span className="flex h-10 w-10 items-center justify-center rounded-lg border">
            <Plus className="h-5 w-5" aria-hidden />
          </span>
          <p className="font-medium">Nenhum produto ainda</p>
          <p className="max-w-xs text-sm text-muted-foreground">
            Cadastre o que a empresa vende, um por um ou por planilha.
          </p>
          {canManage && (
            <div className="mt-2 flex gap-2">
              <Button variant="outline" onClick={() => setImportOpen(true)}>
                <Upload className="mr-1.5 h-4 w-4" /> Importar planilha
              </Button>
              <Button onClick={() => setEditing(null)}>
                <Plus className="mr-1.5 h-4 w-4" /> Novo produto
              </Button>
            </div>
          )}
        </div>
      ) : (
        <div className="grid items-start gap-4 lg:grid-cols-[1fr_16rem]">
          <div className="overflow-hidden rounded-xl border">
            <div className="space-y-3 p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <p className="text-sm text-muted-foreground">
                  A empresa vende{" "}
                  <strong className="text-foreground">
                    {items.length === 1 ? "1 produto" : `${items.length} produtos`}
                  </strong>
                  . A mesma lista vale para o Léo e para os negócios do pipeline.
                </p>
                {canManage && (
                  <div className="flex gap-2">
                    <Button variant="outline" size="sm" onClick={() => setImportOpen(true)}>
                      <Upload className="mr-1.5 h-4 w-4" /> Importar planilha
                    </Button>
                    <Button size="sm" onClick={() => setEditing(null)}>
                      <Plus className="mr-1.5 h-4 w-4" /> Novo produto
                    </Button>
                  </div>
                )}
              </div>
              <div className="relative">
                <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground" />
                <Input
                  className="pl-9"
                  value={search}
                  placeholder="Buscar por nome ou código"
                  aria-label="Buscar por nome ou código"
                  onChange={(e) => setSearch(e.target.value)}
                />
              </div>
            </div>
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead className="border-y bg-muted/40 text-xs text-muted-foreground">
                  <tr>
                    <th className="px-4 py-2 text-left font-medium">Produto</th>
                    <th className="px-3 py-2 text-left font-medium">Variações</th>
                    <th className="px-3 py-2 text-left font-medium">Estoque</th>
                    <th className="px-3 py-2 text-right font-medium">Preço</th>
                    {canManage && <th className="px-4 py-2 text-right font-medium">Ações</th>}
                  </tr>
                </thead>
                <tbody>
                  {products.isLoading && (
                    <tr>
                      <td colSpan={5} className="px-4 py-6 text-center text-muted-foreground">
                        Carregando…
                      </td>
                    </tr>
                  )}
                  {shown.map((item) => {
                    const d = detailsOf(item);
                    return (
                      <tr key={item.id} className={`border-b ${item.active ? "" : "opacity-60"}`}>
                        <td className="px-4 py-2">
                          <div className="flex items-center gap-3">
                            <ProductPhoto companyId={companyId} photoId={d.photoId} />
                            <div className="min-w-0">
                              <p className="truncate font-medium">
                                {item.name}
                                {!item.active && (
                                  <span className="ml-2 text-xs font-normal text-muted-foreground">
                                    inativo
                                  </span>
                                )}
                              </p>
                              {item.description && (
                                <p className="truncate text-xs text-muted-foreground">
                                  {item.description}
                                </p>
                              )}
                            </div>
                          </div>
                        </td>
                        <td className="px-3 py-2 text-muted-foreground">
                          {d.variants.length === 0
                            ? "Nenhuma"
                            : `${d.options.map((o) => o.name).join(" e ") || "Opções"}, ${d.variants.length} variações`}
                        </td>
                        <td className="px-3 py-2 text-muted-foreground">
                          {d.variants.length > 0
                            ? "Por variação"
                            : d.trackStock
                              ? `${item.quantity} ${item.quantity === 1 ? "unidade" : "unidades"}`
                              : "Sem limite"}
                        </td>
                        <td className="px-3 py-2 text-right font-medium tabular-nums">
                          {formatMoney(item.price)}
                        </td>
                        {canManage && (
                          <td className="px-4 py-2">
                            <div className="flex justify-end gap-2">
                              <Button variant="outline" size="sm" onClick={() => setEditing(item)}>
                                Editar
                              </Button>
                              <Button variant="outline" size="sm" onClick={() => setDeleting(item)}>
                                Excluir
                              </Button>
                            </div>
                          </td>
                        )}
                      </tr>
                    );
                  })}
                  {!products.isLoading && shown.length === 0 && (
                    <tr>
                      <td colSpan={5} className="px-4 py-6 text-center text-muted-foreground">
                        Nenhum produto com “{search}”.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
            <div className="flex flex-wrap justify-between gap-2 px-4 py-2 text-xs text-muted-foreground">
              <span>
                {items.length === 1 ? "1 produto" : `${items.length} produtos`},{" "}
                {active === 1 ? "1 ativo" : `${active} ativos`}
              </span>
              <span>Produtos inativos não aparecem para o Léo.</span>
            </div>
          </div>

          <aside className="space-y-4">
            <section className="space-y-2 rounded-xl border p-4">
              <h2 className="text-sm font-semibold">O que falta</h2>
              <p className="text-xs text-muted-foreground">
                Com descrição e foto, o Léo responde melhor e o produto vende mais.
              </p>
              {missing.length === 0 ? (
                <p className="text-xs font-medium text-emerald-600">Nada faltando.</p>
              ) : (
                <ul className="space-y-2">
                  {missing.slice(0, 8).map((item) => {
                    const noPhoto = !detailsById.get(item.id)?.photoId;
                    return (
                      <li key={item.id} className="flex items-center justify-between gap-2">
                        <span className="min-w-0">
                          <span className="block truncate text-sm font-medium">{item.name}</span>
                          <span className="block text-xs text-muted-foreground">
                            {noPhoto && !item.description
                              ? "Sem foto e sem descrição"
                              : noPhoto
                                ? "Sem foto"
                                : "Sem descrição"}
                          </span>
                        </span>
                        {canManage && (
                          <button
                            type="button"
                            className="shrink-0 text-xs font-medium text-primary"
                            onClick={() => setEditing(item)}
                          >
                            {noPhoto ? "Enviar foto" : "Escrever"}
                          </button>
                        )}
                      </li>
                    );
                  })}
                </ul>
              )}
            </section>
            {canManage && (
              <section className="space-y-2 rounded-xl border p-4">
                <h2 className="text-sm font-semibold">Muitos produtos?</h2>
                <p className="text-xs text-muted-foreground">
                  Importe uma planilha com nome, preço e código.
                </p>
                <Button variant="outline" size="sm" onClick={() => setImportOpen(true)}>
                  <Upload className="mr-1.5 h-4 w-4" /> Importar planilha
                </Button>
              </section>
            )}
          </aside>
        </div>
      )}

      <ProductDialog
        open={editing !== undefined}
        onOpenChange={(open) => !open && setEditing(undefined)}
        companyId={companyId}
        item={editing ?? null}
        details={editing ? detailsOf(editing) : null}
        categories={categories}
        saving={saveProduct.isPending}
        onSubmit={submit}
      />

      <VariantsDialog
        open={!!variantsOf}
        onOpenChange={(open) => !open && setVariantsOf(null)}
        productName={variantsOf?.item.name ?? ""}
        productPrice={variantsOf?.item.price ?? null}
        details={variantsOf?.details ?? null}
        saving={saveDetails.isPending}
        onSave={(details) =>
          saveDetails.mutate(details, {
            onSuccess: () => {
              toast.success("Variações salvas");
              setVariantsOf(null);
            },
            onError: (err) => toast.error(apiMessage(err, "Não foi possível salvar as variações.")),
          })
        }
      />

      <ConfirmDialog
        open={!!deleting}
        onOpenChange={(open) => !open && setDeleting(null)}
        title="Excluir produto?"
        description={`"${deleting?.name ?? ""}" será removido do catálogo.`}
        confirmLabel="Excluir"
        variant="destructive"
        isLoading={deleteProduct.isPending}
        onConfirm={() =>
          deleting &&
          deleteProduct.mutate(deleting.id, {
            onSuccess: () => {
              toast.success("Produto excluído");
              setDeleting(null);
            },
            onError: (err) => {
              toast.error(apiMessage(err, "Não foi possível excluir o produto."));
              setDeleting(null);
            },
          })
        }
      />

      <ImportProductsDialog
        open={importOpen}
        onOpenChange={(open) => {
          setImportOpen(open);
          if (!open) {
            setImportResult(null);
            setImportError(null);
          }
        }}
        importing={importProducts.isPending}
        result={importResult}
        error={importError}
        onFile={(file) => {
          setImportError(null);
          setImportResult(null);
          importProducts.mutate(file, {
            onSuccess: setImportResult,
            onError: (err) => setImportError(apiMessage(err, "Não foi possível ler a planilha.")),
          });
        }}
      />
    </div>
  );
}
