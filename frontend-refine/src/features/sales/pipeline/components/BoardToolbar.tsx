"use client";

import { Search } from "lucide-react";
import { t } from "@/i18n";
import { Input } from "@/components/ui/input";
import type { BoardFilters, BoardSort } from "../types/pipeline.types";

const SELECT_CLASS = "h-9 rounded-md border border-input bg-background px-2 text-sm";
const NOBODY = "none";

const SORTS: Record<BoardSort, string> = {
  POSITION: t("funnel.sort.position"),
  STAGE_AGE: t("funnel.sort.stageAge"),
  VALUE: t("funnel.sort.value"),
  NEWEST: t("funnel.sort.newest"),
  CLOSE_DATE: t("funnel.sort.closeDate"),
};

type Props = {
  filters: BoardFilters;
  people: { id: string; name: string }[];
  onChange: (filters: BoardFilters) => void;
};

/** Busca, filtros e ordem do quadro. */
export function BoardToolbar({ filters, people, onChange }: Props) {
  const set = (change: Partial<BoardFilters>) => onChange({ ...filters, ...change });
  return (
    <div className="flex flex-wrap items-center gap-2">
      <div className="relative">
        <Search className="absolute left-2 top-2.5 h-4 w-4 text-muted-foreground" />
        <Input
          className="h-9 w-64 pl-8"
          aria-label={t("funnel.filter.search")}
          placeholder={t("funnel.filter.searchHint")}
          value={filters.q ?? ""}
          onChange={(e) => set({ q: e.target.value || undefined })}
        />
      </div>
      <select
        className={SELECT_CLASS}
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
      <label className="flex items-center gap-1 text-sm text-muted-foreground">
        {t("funnel.filter.from")}
        <input
          type="date"
          className={SELECT_CLASS}
          value={filters.from ?? ""}
          max={filters.to}
          onChange={(e) => set({ from: e.target.value || undefined })}
        />
      </label>
      <label className="flex items-center gap-1 text-sm text-muted-foreground">
        {t("funnel.filter.to")}
        <input
          type="date"
          className={SELECT_CLASS}
          value={filters.to ?? ""}
          min={filters.from}
          onChange={(e) => set({ to: e.target.value || undefined })}
        />
      </label>
      <label className="flex items-center gap-1.5 text-sm">
        <input
          type="checkbox"
          checked={!!filters.stale}
          onChange={(e) => set({ stale: e.target.checked || undefined })}
        />
        {t("funnel.filter.stale")}
      </label>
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
    </div>
  );
}
