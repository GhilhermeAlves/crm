export type ProductOption = { name: string; values: string[] };

export type ProductVariant = {
  id: string | null;
  name: string;
  sku: string | null;
  /** Nulo: usa o preço do produto. */
  price: number | null;
  /** Nulo: ilimitado. */
  stock: number | null;
  active: boolean;
};

/** Foto, código de barras, estoque, vitrine e variações (V197). */
export type ProductDetails = {
  itemId: string;
  photoId: string | null;
  barcode: string | null;
  trackStock: boolean;
  showInStore: boolean;
  options: ProductOption[];
  variants: ProductVariant[];
};

export type ProductImportResult = {
  created: number;
  errors: { line: number; message: string }[];
};

export const emptyDetails = (itemId: string): ProductDetails => ({
  itemId,
  photoId: null,
  barcode: null,
  trackStock: false,
  showInStore: true,
  options: [],
  variants: [],
});

const money = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });

export function formatMoney(value: number | null | undefined): string {
  return value == null ? "—" : money.format(value);
}

/** "49,90", "49.90", "1.234,56" e "R$ 10" viram número; vazio ou inválido = null. */
export function parseMoney(raw: string): number | null {
  let v = raw.replace(/R\$/g, "").replace(/\s/g, "");
  if (!v) return null;
  if (v.includes(",")) v = v.replace(/\./g, "").replace(",", ".");
  const n = Number(v);
  return Number.isFinite(n) && n >= 0 ? n : null;
}

/** Todas as combinações das opções: [["P","M"],["Azul"]] -> ["P / Azul","M / Azul"]. */
export function combinations(options: ProductOption[]): string[] {
  const lists = options.map((o) => o.values).filter((v) => v.length > 0);
  if (lists.length === 0) return [];
  return lists.reduce<string[]>(
    (acc, values) => acc.flatMap((prefix) => values.map((v) => (prefix ? `${prefix} / ${v}` : v))),
    [""],
  );
}

/** "P, M ,, G" -> ["P","M","G"] sem repetir. */
export function splitValues(raw: string): string[] {
  return Array.from(
    new Set(
      raw
        .split(",")
        .map((v) => v.trim())
        .filter(Boolean),
    ),
  );
}

export const TEMPLATE_CSV =
  "nome;descricao;categoria;preco;codigo;codigo_de_barras;estoque\n" +
  "Camiseta básica;Algodão, branca;Roupas;49,90;CAM-001;7891234567890;10\n";
