"use client";

import { useEffect, useState } from "react";
import { Bookmark, CalendarDays, Filter, Search, Trash2 } from "lucide-react";
import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { DateInput } from "@/components/ui/date-input";
import type { BoardFilters, BoardSort } from "../types/pipeline.types";

const SELECT_CLASS = "h-8 rounded-md border border-input bg-background px-1.5 text-xs";
const NOBODY = "none";

const SORTS: Record<BoardSort, string> = {
  POSITION: t("funnel.sort.position"),
  STAGE_AGE: t("funnel.sort.stageAge"),
  VALUE: t("funnel.sort.value"),
  NEWEST: t("funnel.sort.newest"),
  CLOSE_DATE: t("funnel.sort.closeDate"),
};

export type BoardShow = "OPEN" | "CLOSED";

export type SavedFilter = { name: string; filters: BoardFilters };

const compactCurrency = new Intl.NumberFormat("pt-BR", {
  style: "currency",
  currency: "BRL",
  notation: "compact",
});

const storageKey = (pipelineId: string) => `crm.pipeline.savedFilters.${pipelineId}`;

/** Filtros salvos ficam neste navegador, um conjunto por pipeline. */
export function loadSavedFilters(pipelineId: string): SavedFilter[] {
  try {
    const raw = window.localStorage.getItem(storageKey(pipelineId));
    const list = raw ? (JSON.parse(raw) as SavedFilter[]) : [];
    return Array.isArray(list) ? list.filter((item) => item?.name && item.filters) : [];
  } catch {
    return [];
  }
}

function storeSavedFilters(pipelineId: string, list: SavedFilter[]) {
  try {
    window.localStorage.setItem(storageKey(pipelineId), JSON.stringify(list));
  } catch {
    // Sem espaço ou bloqueado: os filtros só não ficam guardados.
  }
}

/** Quantos filtros (fora a busca e a ordem) estão ligados. */
export function activeFilterCount(filters: BoardFilters): number {
  return [
    filters.assignedTo || filters.unassigned,
    filters.from || filters.to,
    filters.stale,
  ].filter(Boolean).length;
}

type Props = {
  filters: BoardFilters;
  people: { id: string; name: string }[];
  onChange: (filters: BoardFilters) => void;
  pipelineId: string;
  show: BoardShow;
  onShowChange: (show: BoardShow) => void;
  /** Negócios em aberto que aparecem no quadro e a soma deles. */
  summary?: {
    count: number;
    value: number;
    /** Nome do item ("negócio", "cliente"…). */
    one?: string;
    many?: string;
    /** Pipeline de gestão: sem valor. */
    showValue?: boolean;
  };
};

/** Busca, filtros, filtros salvos, o que mostrar e a ordem do quadro. */
export function BoardToolbar({
  filters,
  people,
  onChange,
  pipelineId,
  show,
  onShowChange,
  summary,
}: Props) {
  const set = (change: Partial<BoardFilters>) => onChange({ ...filters, ...change });
  const active = activeFilterCount(filters);
  const [saved, setSaved] = useState<SavedFilter[]>([]);
  const [naming, setNaming] = useState(false);
  const [name, setName] = useState("");
  useEffect(() => setSaved(loadSavedFilters(pipelineId)), [pipelineId]);

  const save = () => {
    const clean = name.trim();
    if (!clean) return;
    const next = [...saved.filter((item) => item.name !== clean), { name: clean, filters }];
    setSaved(next);
    storeSavedFilters(pipelineId, next);
    setName("");
    setNaming(false);
  };

  const remove = (target: string) => {
    const next = saved.filter((item) => item.name !== target);
    setSaved(next);
    storeSavedFilters(pipelineId, next);
  };

  return (
    <div className="flex flex-wrap items-center gap-1.5">
      <div className="relative">
        <Search className="absolute left-2 top-2 h-4 w-4 text-muted-foreground" />
        <Input
          className="h-8 w-56 pl-7 text-xs"
          aria-label={t("funnel.filter.search")}
          placeholder={t("funnel.filter.searchHint")}
          value={filters.q ?? ""}
          onChange={(e) => set({ q: e.target.value || undefined })}
        />
      </div>

      <Popover>
        <PopoverTrigger asChild>
          <Button
            variant="outline"
            size="sm"
            className={cn("h-8 text-xs", active > 0 && "border-primary")}
          >
            <Filter className="h-4 w-4" />
            {t("funnel.filter.open")}
            {active > 0 && (
              <span className="rounded-full bg-primary px-1.5 text-xs text-primary-foreground">
                {active}
              </span>
            )}
          </Button>
        </PopoverTrigger>
        <PopoverContent align="start" className="w-72 space-y-3">
          <label className="block space-y-1 text-sm">
            <span className="text-muted-foreground">{t("funnel.filter.assignee")}</span>
            <select
              className={cn(SELECT_CLASS, "w-full")}
              aria-label={t("funnel.filter.assignee")}
              value={filters.unassigned ? NOBODY : (filters.assignedTo ?? "")}
              onChange={(e) =>
                set({
                  unassigned: e.target.value === NOBODY || undefined,
                  assignedTo: e.target.value === NOBODY ? undefined : e.target.value || undefined,
                })
              }
            >
              <option value="">{t("funnel.filter.anyAssignee")}</option>
              <option value={NOBODY}>{t("funnel.card.noAssignee")}</option>
              {people.map((person) => (
                <option key={person.id} value={person.id}>
                  {person.name}
                </option>
              ))}
            </select>
          </label>
          <div className="space-y-1 text-sm">
            <span className="flex items-center gap-1 text-muted-foreground">
              <CalendarDays className="h-3.5 w-3.5" />
              {t("funnel.filter.period")}
            </span>
            <div className="flex items-center gap-1">
              <DateInput
                type="date"
                aria-label={t("funnel.filter.from")}
                className="h-8 min-w-0 flex-1 text-xs"
                value={filters.from ?? ""}
                max={filters.to}
                onChange={(e) => set({ from: e.target.value || undefined })}
              />
              <span className="text-muted-foreground">{t("funnel.filter.to")}</span>
              <DateInput
                type="date"
                aria-label={t("funnel.filter.until")}
                className="h-8 min-w-0 flex-1 text-xs"
                value={filters.to ?? ""}
                min={filters.from}
                onChange={(e) => set({ to: e.target.value || undefined })}
              />
            </div>
          </div>
          <label className="flex items-center gap-1.5 text-sm">
            <input
              type="checkbox"
              checked={!!filters.stale}
              onChange={(e) => set({ stale: e.target.checked || undefined })}
            />
            {t("funnel.filter.stale")}
          </label>
          {active > 0 && (
            <Button
              variant="ghost"
              size="sm"
              className="w-full"
              onClick={() => onChange({ q: filters.q, sort: filters.sort })}
            >
              {t("funnel.filter.clear")}
            </Button>
          )}
        </PopoverContent>
      </Popover>

      <DropdownMenu
        onOpenChange={(open) => {
          if (!open) setNaming(false);
        }}
      >
        <DropdownMenuTrigger asChild>
          <Button variant="outline" size="sm" className="h-8 text-xs">
            <Bookmark className="h-4 w-4" />
            {t("funnel.saved.title")}
          </Button>
        </DropdownMenuTrigger>
        <DropdownMenuContent align="start" className="w-64">
          {saved.length === 0 && (
            <DropdownMenuLabel className="font-normal text-muted-foreground">
              {t("funnel.saved.empty")}
            </DropdownMenuLabel>
          )}
          {saved.map((item) => (
            <DropdownMenuItem
              key={item.name}
              className="justify-between gap-2"
              onSelect={() => onChange({ ...item.filters, sort: item.filters.sort ?? "POSITION" })}
            >
              <span className="truncate">{item.name}</span>
              <button
                type="button"
                aria-label={t("funnel.saved.remove", { name: item.name })}
                className="rounded p-0.5 text-muted-foreground hover:text-destructive"
                onClick={(e) => {
                  e.stopPropagation();
                  e.preventDefault();
                  remove(item.name);
                }}
              >
                <Trash2 className="h-3.5 w-3.5" />
              </button>
            </DropdownMenuItem>
          ))}
          <DropdownMenuSeparator />
          {naming ? (
            <form
              className="flex gap-1 p-1"
              onSubmit={(e) => {
                e.preventDefault();
                save();
              }}
            >
              <Input
                autoFocus
                className="h-8"
                maxLength={60}
                aria-label={t("funnel.saved.name")}
                placeholder={t("funnel.saved.name")}
                value={name}
                onChange={(e) => setName(e.target.value)}
                onKeyDown={(e) => e.stopPropagation()}
              />
              <Button type="submit" size="sm" className="h-8" disabled={!name.trim()}>
                {t("common.save")}
              </Button>
            </form>
          ) : (
            <DropdownMenuItem
              onSelect={(e) => {
                e.preventDefault();
                setNaming(true);
              }}
            >
              {t("funnel.saved.add")}
            </DropdownMenuItem>
          )}
        </DropdownMenuContent>
      </DropdownMenu>

      <label className="flex items-center gap-1 text-xs text-muted-foreground">
        {t("funnel.show.label")}
        <select
          className={SELECT_CLASS}
          aria-label={t("funnel.show.label")}
          value={show}
          onChange={(e) => onShowChange(e.target.value as BoardShow)}
        >
          <option value="OPEN">{t("funnel.show.open")}</option>
          <option value="CLOSED">{t("funnel.show.closed")}</option>
        </select>
      </label>

      {show === "OPEN" && (
        <label className="flex items-center gap-1 text-xs text-muted-foreground">
          {t("funnel.sort.short")}
          <select
            className={SELECT_CLASS}
            aria-label={t("funnel.sort.label")}
            value={filters.sort}
            onChange={(e) => set({ sort: e.target.value as BoardSort })}
          >
            {(Object.keys(SORTS) as BoardSort[]).map((sort) => (
              <option key={sort} value={sort}>
                {SORTS[sort]}
              </option>
            ))}
          </select>
        </label>
      )}

      {summary && show === "OPEN" && (
        <p className="ml-auto text-xs tabular-nums text-muted-foreground">
          {`${summary.count} ${summary.count === 1 ? (summary.one ?? "negócio") : (summary.many ?? "negócios")}`}
          {summary.showValue !== false && ` · ${compactCurrency.format(summary.value)}`}
        </p>
      )}
    </div>
  );
}
