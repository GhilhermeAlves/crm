"use client";

import { useState, type DragEvent, type ReactNode } from "react";
import { Plus } from "lucide-react";
import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import type { Board, BoardCard, BoardColumn } from "../types/pipeline.types";
import { isStageColumn } from "../utils/board";
import { OpportunityCard, type CardTab, type StageOption } from "./OpportunityCard";
import { ALL_CARD_FIELDS, type CardFields } from "../utils/cardFields";
import type { PipelineDisplay } from "../types/pipeline.types";
import { DEFAULT_DISPLAY, itemNames, newItemLabel } from "../utils/pipelineDisplay";

type Props = {
  board: Board;
  /** Coluna antes das etapas. */
  leading?: ReactNode;
  /** Ordem manual: dá para escolher o lugar do cartão dentro da coluna. */
  manualOrder: boolean;
  canMove?: boolean;
  canWin?: boolean;
  canLose?: boolean;
  canDelete?: boolean;
  onMove: (card: BoardCard, stageId: string, afterId?: string) => void;
  onWin: (card: BoardCard) => void;
  onLost: (card: BoardCard) => void;
  onDelete: (card: BoardCard) => void;
  onOpen: (card: BoardCard, tab?: CardTab) => void;
  /** "+" do cartão: nova atividade. */
  onActivity?: (card: BoardCard) => void;
  onReopen: (card: BoardCard) => void;
  /** "+ Novo negócio" no fim de cada etapa. */
  onCreate?: (stageId: string) => void;
  cardFields?: CardFields;
  /** Nome do item, tipo e colunas de fechamento do pipeline. */
  display?: PipelineDisplay;
};

const compactCurrency = new Intl.NumberFormat("pt-BR", {
  style: "currency",
  currency: "BRL",
  notation: "compact",
});

/** Uma coluna por etapa, mais Ganhas e Perdidas. Move arrastando, pelos botões ou pelo menu. */
export function PipelineBoard({
  board,
  leading,
  manualOrder,
  canMove = false,
  canWin = false,
  canLose = false,
  canDelete = false,
  onMove,
  onWin,
  onLost,
  onDelete,
  onOpen,
  onActivity,
  onReopen,
  onCreate,
  cardFields,
  display,
}: Props) {
  const view = display ?? DEFAULT_DISPLAY;
  const sales = view.kind === "SALES";
  const fields = cardFields && !sales ? { ...cardFields, value: false } : cardFields;
  const [dragging, setDragging] = useState<BoardCard | null>(null);
  const stages: StageOption[] = board.columns
    .filter((column) => isStageColumn(column.key))
    .map((column) => ({
      id: column.key,
      name: column.name ?? "",
      probability: column.probability ?? 0,
      color: column.color,
    }));
  const lastStageId = stages[stages.length - 1]?.id;

  const accepts = (column: BoardColumn): boolean => {
    if (!dragging) return false;
    if (column.key === "WON") return canWin;
    if (column.key === "LOST") return canLose;
    return canMove && (manualOrder || dragging.stageId !== column.key);
  };

  const drop = (column: BoardColumn, afterId?: string) => {
    const card = dragging;
    setDragging(null);
    if (!card || !accepts(column)) return;
    if (column.key === "WON") return onWin(card);
    if (column.key === "LOST") return onLost(card);
    const current = column.cards.findIndex((c) => c.id === card.id);
    // Soltou no mesmo lugar.
    if (current >= 0 && column.cards[current - 1]?.id === afterId) return;
    onMove(card, column.key, manualOrder ? afterId : undefined);
  };

  return (
    <div className="flex min-h-[24rem] flex-1 items-stretch gap-2 overflow-x-auto pb-1 lg:min-h-0">
      {leading}
      {board.columns
        .filter(
          (column) =>
            (column.key !== "WON" || view.showWon) && (column.key !== "LOST" || view.showLost),
        )
        .map((column) => (
          <Column
            display={view}
            key={column.key}
            column={column}
            accepts={accepts(column)}
            draggingId={dragging?.id}
            onDropCard={(afterId) => drop(column, afterId)}
            onCreate={
              onCreate && isStageColumn(column.key) ? () => onCreate(column.key) : undefined
            }
          >
            {column.cards.map((card) => (
              <li
                key={card.id}
                data-card={card.id}
                draggable={card.status === "OPEN" && (canMove || canWin || canLose)}
                onDragStart={(e) => {
                  e.dataTransfer.setData("text/plain", card.id);
                  e.dataTransfer.effectAllowed = "move";
                  setDragging(card);
                }}
                onDragEnd={() => setDragging(null)}
                className={cn(
                  card.status === "OPEN" && canMove && "cursor-grab",
                  dragging?.id === card.id && "opacity-50",
                )}
              >
                <OpportunityCard
                  card={card}
                  stages={stages}
                  fields={fields ?? (sales ? undefined : { ...ALL_CARD_FIELDS, value: false })}
                  canMove={canMove}
                  canDelete={canDelete}
                  onMoveTo={(stageId) => onMove(card, stageId)}
                  onWin={canWin ? () => onWin(card) : undefined}
                  onLost={canLose ? () => onLost(card) : undefined}
                  onDelete={() => onDelete(card)}
                  onOpen={(tab) => onOpen(card, tab)}
                  onActivity={onActivity ? () => onActivity(card) : undefined}
                  onReopen={canWin || canLose ? () => onReopen(card) : undefined}
                />
              </li>
            ))}
          </Column>
        ))}
    </div>
  );
}

/** Último cartão acima do ponto em que o mouse soltou. */
function cardAbove(event: DragEvent<HTMLElement>, draggingId?: string): string | undefined {
  let above: string | undefined;
  event.currentTarget.querySelectorAll<HTMLElement>("[data-card]").forEach((element) => {
    const id = element.dataset.card;
    const box = element.getBoundingClientRect();
    if (id !== draggingId && box.top + box.height / 2 < event.clientY) above = id;
  });
  return above;
}

function Column({
  column,
  accepts,
  draggingId,
  onDropCard,
  onCreate,
  display,
  children,
}: {
  display: PipelineDisplay;
  column: BoardColumn;
  accepts: boolean;
  draggingId?: string;
  onDropCard: (afterId?: string) => void;
  onCreate?: () => void;
  children: ReactNode;
}) {
  const [over, setOver] = useState(false);
  const stage = isStageColumn(column.key);
  const name = stage
    ? (column.name ?? "")
    : column.key === "WON"
      ? (display.wonName ?? t("funnel.column.won"))
      : (display.lostName ?? t("funnel.column.lost"));
  const color =
    column.key === "WON"
      ? (display.wonColor ?? column.color)
      : column.key === "LOST"
        ? (display.lostColor ?? column.color)
        : column.color;
  return (
    <section
      aria-label={name}
      className={cn(
        "flex h-full min-w-[13rem] flex-1 basis-0 flex-col rounded-xl border bg-muted/40",
        over && accepts && "ring-2 ring-primary",
      )}
      onDragOver={(e) => {
        if (!accepts) return;
        e.preventDefault();
        setOver(true);
      }}
      onDragLeave={() => setOver(false)}
      onDrop={(e) => {
        e.preventDefault();
        setOver(false);
        onDropCard(cardAbove(e, draggingId));
      }}
    >
      <header
        className="rounded-t-xl border-t-[3px] px-2.5 pb-1.5 pt-1.5"
        style={{ borderTopColor: color ?? "hsl(var(--border))" }}
      >
        <div className="flex items-center justify-between gap-2">
          <p className="truncate text-xs font-semibold">{name}</p>
          <span className="shrink-0 rounded-full bg-background px-2 text-xs tabular-nums text-muted-foreground">
            {column.total}
          </span>
        </div>
        <p className="text-[11px] text-muted-foreground">
          {display.kind === "SALES" && (
            <span className="font-medium tabular-nums text-foreground/80">
              {`${compactCurrency.format(column.value)} · `}
            </span>
          )}
          {stage
            ? display.kind === "SALES"
              ? `${column.probability ?? 0}%`
              : t("funnel.column.items", { n: column.total, items: itemNames(display).many })
            : t("funnel.column.last30")}
          {column.stale > 0 && (
            <span className="text-amber-700 dark:text-amber-400">
              {` · ${t("funnel.column.stale", { n: column.stale })}`}
            </span>
          )}
        </p>
      </header>
      <ul className="flex min-h-0 flex-1 flex-col gap-1.5 overflow-y-auto p-1.5">
        {column.cards.length === 0 && (
          <li className="py-4 text-center text-xs text-muted-foreground">
            {t("funnel.column.empty")}
          </li>
        )}
        {children}
      </ul>
      {onCreate && (
        <button
          type="button"
          onClick={onCreate}
          className="flex items-center justify-center gap-1 rounded-b-xl border-t px-2 py-1 text-[11px] text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
        >
          <Plus className="h-3.5 w-3.5" />
          {newItemLabel(display)}
        </button>
      )}
    </section>
  );
}
