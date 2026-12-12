"use client";

import { useState } from "react";
import {
  ChevronLeft,
  Filter,
  LayoutList,
  MoreHorizontal,
  Pencil,
  Plus,
  Search,
  Trash2,
  UserPlus,
} from "lucide-react";
import { t } from "@/i18n";
import { LionIcon } from "@/components/brand/LionIcon";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import type { Pipeline } from "../types/pipeline.types";

export type PipelineAction = "edit" | "card" | "entry" | "playbook" | "delete";

type Props = {
  pipelines: Pipeline[];
  activeId: string | null;
  /** Negócios em aberto do pipeline aberto (os outros só mostram o número ao abrir). */
  activeCount: number;
  onSelect: (id: string) => void;
  /** Abre o "Novo pipeline"; só para quem pode criar pipelines. */
  onAdd?: () => void;
  /** Ações do menu "…"; sem ele (sem permissão), o menu só tem o que todos podem. */
  onAction?: (action: PipelineAction, pipeline: Pipeline) => void;
  /** Pode editar, entrada de leads e excluir. */
  canManage?: boolean;
  /** Esconde a lista; a página mostra o botão de três traços para voltar. */
  onCollapse: () => void;
};

/** Lista de pipelines ao lado do quadro: busca, menu de cada um, recolher e "Adicionar pipeline". */
export function PipelineSidebar({
  pipelines,
  activeId,
  activeCount,
  onSelect,
  onAdd,
  onAction,
  canManage = false,
  onCollapse,
}: Props) {
  const [q, setQ] = useState("");
  const shown = pipelines.filter((p) => p.name.toLowerCase().includes(q.trim().toLowerCase()));
  // Sem grupo primeiro; depois cada grupo em ordem alfabética.
  const groups = Array.from(
    shown.reduce((map, p) => {
      const group = p.display?.groupName?.trim() || null;
      map.set(group, [...(map.get(group) ?? []), p]);
      return map;
    }, new Map<string | null, Pipeline[]>()),
  ).sort(([a], [b]) => (a === null ? -1 : b === null ? 1 : a.localeCompare(b, "pt-BR")));

  return (
    <aside
      aria-label={t("funnel.pipelines")}
      className="hidden w-56 shrink-0 flex-col rounded-xl border bg-card lg:flex"
    >
      <div className="flex items-center justify-between px-3 pb-2 pt-3">
        <p className="text-sm font-semibold">{t("funnel.pipelines")}</p>
        <Button
          variant="ghost"
          size="icon"
          className="h-6 w-6"
          aria-label={t("funnel.pipelines.collapse")}
          title={t("funnel.pipelines.collapse")}
          onClick={onCollapse}
        >
          <ChevronLeft className="h-4 w-4" />
        </Button>
      </div>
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
        {groups.map(([group, items]) => (
          <li key={group ?? ""}>
            {group && (
              <p className="px-2 pb-0.5 pt-2 text-[11px] font-medium uppercase tracking-wide text-muted-foreground">
                {group}
              </p>
            )}
            <ul className="space-y-0.5">
              {items.map((p) => {
                const active = p.id === activeId;
                return (
                  <li
                    key={p.id}
                    className={cn(
                      "group flex items-center rounded-lg transition-colors hover:bg-muted",
                      active && "bg-primary/10 text-primary",
                    )}
                  >
                    <button
                      type="button"
                      aria-current={active ? "page" : undefined}
                      onClick={() => onSelect(p.id)}
                      className={cn(
                        "flex min-w-0 flex-1 items-center gap-2 px-2 py-1.5 text-left text-sm",
                        active && "font-medium",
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
                    {onAction && (
                      <DropdownMenu>
                        <DropdownMenuTrigger asChild>
                          <Button
                            variant="ghost"
                            size="icon"
                            className="mr-1 h-6 w-6 shrink-0 opacity-0 focus-visible:opacity-100 group-hover:opacity-100 data-[state=open]:opacity-100"
                            aria-label={t("funnel.pipelineMenu.more", { name: p.name })}
                          >
                            <MoreHorizontal className="h-4 w-4" />
                          </Button>
                        </DropdownMenuTrigger>
                        <DropdownMenuContent align="start">
                          {canManage && (
                            <DropdownMenuItem onSelect={() => onAction("edit", p)}>
                              <Pencil className="mr-2 h-4 w-4" />
                              {t("funnel.pipelineMenu.edit")}
                            </DropdownMenuItem>
                          )}
                          <DropdownMenuItem onSelect={() => onAction("card", p)}>
                            <LayoutList className="mr-2 h-4 w-4" />
                            {t("funnel.pipelineMenu.card")}
                          </DropdownMenuItem>
                          {canManage && (
                            <DropdownMenuItem onSelect={() => onAction("entry", p)}>
                              <UserPlus className="mr-2 h-4 w-4" />
                              {t("funnel.pipelineMenu.entry")}
                            </DropdownMenuItem>
                          )}
                          <DropdownMenuItem onSelect={() => onAction("playbook", p)}>
                            <LionIcon className="mr-2 h-4 w-4" />
                            {t("funnel.pipelineMenu.playbook")}
                          </DropdownMenuItem>
                          {canManage && (
                            <>
                              <DropdownMenuSeparator />
                              <DropdownMenuItem
                                className="text-destructive"
                                onSelect={() => onAction("delete", p)}
                              >
                                <Trash2 className="mr-2 h-4 w-4" />
                                {t("funnel.pipelineMenu.delete")}
                              </DropdownMenuItem>
                            </>
                          )}
                        </DropdownMenuContent>
                      </DropdownMenu>
                    )}
                  </li>
                );
              })}
            </ul>
          </li>
        ))}
      </ul>
      {onAdd && (
        <div className="border-t p-2">
          <Button variant="outline" size="sm" className="w-full border-dashed" onClick={onAdd}>
            <Plus className="h-4 w-4" />
            {t("funnel.pipelines.add")}
          </Button>
        </div>
      )}
    </aside>
  );
}
