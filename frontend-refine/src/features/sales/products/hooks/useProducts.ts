import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { CatalogService } from "@/features/masterdata/catalog/services/catalog.service";
import type {
  CatalogCategory,
  CatalogItem,
} from "@/features/masterdata/catalog/types/catalog.types";
import { InventoryService } from "@/features/masterdata/inventory/services/inventory.service";
import { StorageService } from "@/features/masterdata/storage/services/storage.service";
import { ProductsService } from "../services/products.service";
import type { ProductDetails } from "../types";

export function useProducts(companyId: string | null) {
  return useQuery({
    queryKey: ["catalog", companyId, "products"],
    queryFn: () => CatalogService.listAll(companyId as string, { type: "PRODUCT" }),
    enabled: !!companyId,
  });
}

export function useProductDetails(companyId: string | null) {
  return useQuery({
    queryKey: ["catalog", companyId, "product-details"],
    queryFn: () => ProductsService.listDetails(companyId as string),
    enabled: !!companyId,
  });
}

/** Foto do produto: baixa com o login e vira URL local. */
export function useProductPhoto(companyId: string | null, photoId: string | null) {
  return useQuery({
    queryKey: ["product-photo", companyId, photoId],
    queryFn: async () =>
      URL.createObjectURL(await StorageService.download(companyId as string, photoId as string)),
    enabled: !!companyId && !!photoId,
    staleTime: Infinity,
  });
}

export type ProductForm = {
  name: string;
  description: string;
  category: string;
  price: number | null;
  sku: string;
  barcode: string;
  trackStock: boolean;
  quantity: number;
  showInStore: boolean;
  /** Foto nova para enviar; undefined mantém, null remove. */
  photo?: File | null;
};

/**
 * Cria ou altera o produto: item do catálogo, foto, detalhes e acerto do estoque (movimento de
 * entrada ou saída com a diferença).
 */
export function useSaveProduct(companyId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async ({
      item,
      details,
      form,
    }: {
      item: CatalogItem | null;
      details: ProductDetails | null;
      form: ProductForm;
    }): Promise<{ item: CatalogItem; details: ProductDetails }> => {
      const id = companyId as string;
      const request = {
        type: "PRODUCT" as const,
        name: form.name.trim(),
        description: form.description.trim() || undefined,
        category: (form.category.trim() || undefined) as CatalogCategory | undefined,
        price: form.price,
        currency: "BRL",
        sku: form.sku.trim() || undefined,
        unit: item?.unit ?? null,
        minStock: item?.minStock ?? 0,
      };
      const saved = item
        ? await CatalogService.update(id, item.id, request)
        : await CatalogService.create(id, request);
      let photoId = details?.photoId ?? null;
      if (form.photo) photoId = (await StorageService.upload(id, form.photo)).id;
      if (form.photo === null) photoId = null;
      const savedDetails = await ProductsService.saveDetails(id, {
        itemId: saved.id,
        photoId,
        barcode: form.barcode.trim() || null,
        trackStock: form.trackStock,
        showInStore: form.showInStore,
        options: details?.options ?? [],
        variants: details?.variants ?? [],
      });
      const diff = form.trackStock ? form.quantity - saved.quantity : 0;
      if (diff !== 0) {
        await InventoryService.registerMovement(id, saved.id, {
          type: diff > 0 ? "ENTRADA" : "SAIDA",
          quantity: Math.abs(diff),
          note: "Ajuste pela tela Produtos",
        });
      }
      return { item: saved, details: savedDetails };
    },
    onSettled: () => queryClient.invalidateQueries({ queryKey: ["catalog", companyId] }),
  });
}

export function useSaveProductDetails(companyId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (details: ProductDetails) =>
      ProductsService.saveDetails(companyId as string, details),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ["catalog", companyId] }),
  });
}

export function useDeleteProduct(companyId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (itemId: string) => ProductsService.remove(companyId as string, itemId),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ["catalog", companyId] }),
  });
}

export function useImportProducts(companyId: string | null) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (file: File) => ProductsService.importFile(companyId as string, file),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ["catalog", companyId] }),
  });
}
