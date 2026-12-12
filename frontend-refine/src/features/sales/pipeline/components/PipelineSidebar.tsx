"use client";

import { useState, type FormEvent } from "react";
import { Filter, Plus, Search } from "lucide-react";
import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import type { Pipeline } from "../types/pipeline.types";

type Props = {
  pipelines: Pipeline[];
  activeId: string | null;
  /** Negócios em aberto do pipeline aberto (os outros só mostram o número ao abrir). */
  activeCount: number;
  onSelect: (id: string) => void;
  /** Só para quem pode criar pipelines. */
  onCreate?: (name: string) => void;
  creating?: boolean;
};

/** Lista de pipelines ao lado do quadro, com busca e "Adicionar pipeline". */
export function PipelineSidebar({
  pipelines,
  activeId,
  activeCount,
  onSelect,
  onCreate,
  creating,
}: Props) {
  const [q, setQ] = useState("");
  const [adding, setAdding] = useState(false);
  const [name, setName] = useState("");
  const shown = pipelines.filter((p) => p.name.toLowerCase().includes(q.trim().toLowerCase()));

  const submit = (e: FormEvent) => {
    e.preventDefault();
    if (!name.trim() || !onCreate) return;
    onCreate(name.trim());
    setName("");
    setAdding(false);
  };

  return (
    <aside
      aria-label={t("funnel.pipelines")}
      className="hidden w-56 shrink-0 flex-col rounded-xl border bg-card lg:flex"
    >
      <p className="px-3 pb-2 pt-3 text-sm font-semibold">{t("funnel.pipelines")}</p>
      <div className="relative px-3">
        <Search className="pointer-events-none absolute left-5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-muted-foreground" />
        <Input
          value={q}
          onChange={(e) => setQ(e.target.value)}
          placeholder={t("funnel.pipelines.search")}
          aria-label={t("funnel.pipelines.search")}
          className="h-8 pl-7 text-sm"
        />
      </div>
      <ul className="mt-2 flex-1 space-y-0.5 overflow-y-auto px-2">
        {shown.map((p) => {
          const active = p.id === activeId;
          return (
            <li key={p.id}>
              <button
                type="button"
                aria-current={active ? "page" : undefined}
                onClick={() => onSelect(p.id)}
                className={cn(
                  "flex w-full items-center gap-2 rounded-lg px-2 py-1.5 text-left text-sm transition-colors hover:bg-muted",
                  active && "bg-primary/10 font-medium text-primary",
                )}
              >
                <Filter className="h-3.5 w-3.5 shrink-0" />
                <span className="min-w-0 flex-1 truncate">{p.name}</span>
                {active && (
                  <span className="shrink-0 text-xs tabular-nums text-muted-foreground">
                    {activeCount}
                  </span>
                )}
              </button>
            </li>
          );
        })}
      </ul>
      {onCreate && (
        <div className="border-t p-2">
          {adding ? (
            <form onSubmit={submit} className="space-y-2">
              <Input
                autoFocus
                value={name}
                maxLength={100}
                onChange={(e) => setName(e.target.value)}
                placeholder={t("funnel.pipelines.name")}
                aria-label={t("funnel.pipelines.name")}
                className="h-8 text-sm"
              />
              <div className="flex justify-end gap-1">
                <Button type="button" variant="ghost" size="sm" onClick={() => setAdding(false)}>
                  {t("common.cancel")}
                </Button>
                <Button type="submit" size="sm" disabled={!name.trim() || creating}>
                  {t("common.save")}
                </Button>
              </div>
            </form>
          ) : (
            <Button
              variant="outline"
              size="sm"
              className="w-full border-dashed"
              onClick={() => setAdding(true)}
            >
              <Plus className="h-4 w-4" />
              {t("funnel.pipelines.add")}
            </Button>
          )}
        </div>
      )}
    </aside>
  );
}
