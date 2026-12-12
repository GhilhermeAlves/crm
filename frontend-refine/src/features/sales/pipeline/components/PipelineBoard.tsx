"use client";

import { useState, type DragEvent, type ReactNode } from "react";
import { Plus } from "lucide-react";
import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import type { Board, BoardCard, BoardColumn } from "../types/pipeline.types";
import { isStageColumn, shiftTarget } from "../utils/board";
import { OpportunityCard, type StageOption } from "./OpportunityCard";
import type { CardFields } from "../utils/cardFields";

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
  onOpen: (card: BoardCard) => void;
  onReopen: (card: BoardCard) => void;
  /** "+ Novo negócio" no fim de cada etapa. */
  onCreate?: (stageId: string) => void;
  cardFields?: CardFields;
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
  onReopen,
  onCreate,
  cardFields,
}: Props) {
  const [dragging, setDragging] = useState<BoardCard | null>(null);
  const stages: StageOption[] = board.columns
    .filter((column) => isStageColumn(column.key))
    .map((column) => ({
      id: column.key,
      name: column.name ?? "",
      probability: column.probability ?? 0,
    }));
  const lastStageId = stages[stages.length - 1]?.id;

  const accepts = (column: BoardColumn): boolean => {
    if (!dragging) return false;
    if (column.key === "WON") return canWin && dragging.stageId === lastStageId;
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
    <div className="flex min-h-0 flex-1 gap-2 overflow-x-auto pb-1">
      {leading}
      {board.columns.map((column) => (
        <Column
          key={column.key}
          column={column}
          accepts={accepts(column)}
          draggingId={dragging?.id}
          onDropCard={(afterId) => drop(column, afterId)}
          onCreate={onCreate && isStageColumn(column.key) ? () => onCreate(column.key) : undefined}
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
                fields={cardFields}
                canMove={canMove}
                canWin={canWin}
                canLose={canLose}
                canDelete={canDelete}
                onMoveTo={(stageId) => onMove(card, stageId)}
                onShift={
                  manualOrder
                    ? (step) => {
                        const target = shiftTarget(column.cards, card.id, step);
                        if (target) onMove(card, column.key, target.afterId);
                      }
                    : undefined
                }
                onWin={() => onWin(card)}
                onLost={() => onLost(card)}
                onDelete={() => onDelete(card)}
                onOpen={() => onOpen(card)}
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
  children,
}: {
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
      ? t("funnel.column.won")
      : t("funnel.column.lost");
  return (
    <section
      aria-label={name}
      className={cn(
        "flex max-h-full min-w-[13rem] flex-1 basis-0 flex-col rounded-xl border bg-muted/40",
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
        style={{ borderTopColor: column.color ?? "hsl(var(--border))" }}
      >
        <div className="flex items-center justify-between gap-2">
          <p className="truncate text-xs font-semibold">{name}</p>
          <span className="shrink-0 rounded-full bg-background px-2 text-xs tabular-nums text-muted-foreground">
            {column.total}
          </span>
        </div>
        <p className="text-[11px] text-muted-foreground">
          <span className="font-medium tabular-nums text-foreground/80">
            {compactCurrency.format(column.value)}
          </span>
          {` · ${stage ? `${column.probability ?? 0}%` : t("funnel.column.last30")}`}
          {column.stale > 0 && (
            <span className="text-amber-700 dark:text-amber-400">
              {` · ${t("funnel.column.stale", { n: column.stale })}`}
            </span>
          )}
        </p>
      </header>
      <ul className="flex flex-1 flex-col gap-1.5 overflow-y-auto p-1.5">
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
          {t("funnel.column.new")}
        </button>
      )}
    </section>
  );
}
