import type { Pipeline, PipelineDisplay } from "../types/pipeline.types";

export const DEFAULT_DISPLAY: PipelineDisplay = {
  groupName: null,
  kind: "SALES",
  itemLabel: null,
  itemPlural: null,
  showWon: true,
  wonName: null,
  wonColor: null,
  showLost: true,
  lostName: null,
  lostColor: null,
};

/** Nomes prontos para o item; "CUSTOM" deixa a pessoa escrever. */
export const ITEM_LABELS = [
  { key: "DEFAULT", one: "negócio", many: "negócios" },
  { key: "CLIENT", one: "cliente", many: "clientes" },
  { key: "CASE", one: "caso", many: "casos" },
  { key: "PROCESS", one: "processo", many: "processos" },
] as const;

export const CLOSING_COLORS = [
  "#3b82f6",
  "#8b5cf6",
  "#f59e0b",
  "#10b981",
  "#22c55e",
  "#ef4444",
  "#f97316",
  "#6b7280",
  "#6366f1",
  "#06b6d4",
  "#14b8a6",
  "#84cc16",
  "#eab308",
  "#ec4899",
  "#d946ef",
  "#a16207",
];

export function displayOf(pipeline: Pipeline | null | undefined): PipelineDisplay {
  return { ...DEFAULT_DISPLAY, ...(pipeline?.display ?? {}) };
}

/** "negócio"/"negócios" ou o nome escolhido. */
export function itemNames(display: PipelineDisplay): { one: string; many: string } {
  const one = display.itemLabel?.trim() || "negócio";
  const many = display.itemPlural?.trim() || (display.itemLabel ? `${one}s` : "negócios");
  return { one, many };
}

/** "Novo negócio", "Novo cliente"… */
export function newItemLabel(display: PipelineDisplay): string {
  const { one } = itemNames(display);
  return `Novo ${one}`;
}
