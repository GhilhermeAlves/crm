import type { PageResponse } from "@/types/page";
import type { StockUnit } from "@/features/masterdata/inventory/types/inventory.types";

export type CatalogItemType = "PRODUCT" | "SERVICE";

export type CatalogCategory =
  "EPI" | "INSTRUMENTO" | "MATERIAL_DE_CONSUMO" | "MEDICAMENTO" | "OUTROS";

export const CATALOG_CATEGORY_LABELS: Record<CatalogCategory, string> = {
  EPI: "EPI",
  INSTRUMENTO: "Instrumento",
  MATERIAL_DE_CONSUMO: "Material de consumo",
  MEDICAMENTO: "Medicamento",
  OUTROS: "Outros",
};

export const CATALOG_CATEGORIES = Object.keys(CATALOG_CATEGORY_LABELS) as CatalogCategory[];

export type CatalogItem = {
  id: string;
  companyId: string;
  type: CatalogItemType;
  name: string;
  description: string | null;
  category: CatalogCategory | null;
  price: number | null;
  currency: string;
  sku: string | null;
  unit: StockUnit | null;
  minStock: number;
  quantity: number;
  /** Sob encomenda: feito depois do pedido, vende sem olhar o estoque. */
  madeToOrder?: boolean;
  active: boolean;
  createdAt: string;
  updatedAt: string;
};

export type CatalogItemRequest = {
  type: CatalogItemType;
  name: string;
  description?: string;
  category?: CatalogCategory;
  price?: number | null;
  currency?: string;
  sku?: string;
  unit?: StockUnit | null;
  minStock?: number;
  madeToOrder?: boolean;
};

export type CatalogFilters = {
  q?: string;
  type?: CatalogItemType;
  active?: boolean;
  page?: number;
  pageSize?: number;
};

export type CatalogPage = PageResponse<CatalogItem>;

export type CatalogLookupItem = Pick<CatalogItem, "id" | "name" | "price" | "currency">;

export const CATALOG_TYPE_LABELS: Record<CatalogItemType, string> = {
  PRODUCT: "Produto",
  SERVICE: "Serviço",
};

export function formatPrice(item: Pick<CatalogItem, "price" | "currency">): string {
  if (item.price == null) return "Sob consulta";
  return new Intl.NumberFormat("pt-BR", { style: "currency", currency: item.currency }).format(
    item.price,
  );
}
