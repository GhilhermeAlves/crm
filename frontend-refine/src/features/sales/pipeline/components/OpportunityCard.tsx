"use client";

import {
  ArrowLeftRight,
  ArrowUpRight,
  Clock,
  MessageCircleOff,
  Plus,
  RotateCcw,
  Trash2,
  UserRound,
} from "lucide-react";
import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import type { BoardCard } from "../types/pipeline.types";
import { formatCurrency } from "../schemas/pipeline.schema";
import { daysWithoutReply, stageAge, temperature } from "../utils/board";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { PersonAvatar } from "./PersonAvatar";
import { ALL_CARD_FIELDS, type CardFields } from "../utils/cardFields";

const TEMP_STYLE = {
  HOT: "bg-red-500/15 text-red-700 dark:text-red-400",
  WARM: "bg-amber-500/15 text-amber-700 dark:text-amber-400",
  COLD: "bg-sky-500/15 text-sky-700 dark:text-sky-400",
} as const;

export type StageOption = { id: string; name: string; probability: number; color?: string | null };

/** Aba do negócio que o cartão pede para abrir. */
export type CardTab = "summary" | "conversation" | "activities";

type Props = {
  card: BoardCard;
  /** Etapas do funil, na ordem do quadro. */
  stages: StageOption[];
  canMove?: boolean;
  canDelete?: boolean;
  onMoveTo?: (stageId: string) => void;
  onWin?: () => void;
  onLost?: () => void;
  onDelete?: () => void;
  onOpen?: (tab?: CardTab) => void;
  /** "+": nova atividade do negócio. */
  onActivity?: () => void;
  onReopen?: () => void;
  /** O que aparece no cartão; sem ele, o padrão. */
  fields?: CardFields;
};

const ICON_BUTTON =
  "flex h-5 w-5 items-center justify-center rounded border bg-background text-muted-foreground hover:text-foreground";

/**
 * Cartão do negócio, como no ClickMassa: ganhar e perder ficam no negócio aberto (ou arrastando
 * para as colunas Ganho e Perdido). Ao passar o mouse: nova atividade, abrir conversa e mover.
 */
export function OpportunityCard({
  card,
  stages,
  canMove = false,
  canDelete = false,
  onMoveTo,
  onWin,
  onLost,
  onDelete,
  onOpen,
  onActivity,
  onReopen,
  fields: show = ALL_CARD_FIELDS,
}: Props) {
  const open = card.status === "OPEN";
  const index = stages.findIndex((stage) => stage.id === card.stageId);
  const stage = stages[index];
  const hue = Math.round(
    210 - 68 * (stages.length > 1 ? Math.max(0, index) / (stages.length - 1) : 1),
  );
  const accent = card.status === "LOST" ? "hsl(0 70% 45%)" : `hsl(${open ? hue : 142} 70% 45%)`;
  const temp = temperature(card.lastInboundAt);
  const noReply = daysWithoutReply(card);
  const others = stages.filter((option) => option.id !== card.stageId);

  return (
    <div
      className={cn(
        "group relative space-y-0.5 rounded-md border border-l-[3px] bg-card px-2 py-1.5 text-[11px] shadow-sm transition-shadow hover:shadow-md",
        card.stale && "ring-1 ring-amber-500",
      )}
      style={{ borderLeftColor: accent }}
    >
      <div className="flex items-center gap-1.5">
        {show.avatar && (
          <PersonAvatar
            name={card.contactName ?? card.title}
            src={card.avatarUrl}
            className="h-5 w-5 text-[9px]"
          />
        )}
        {onOpen ? (
          <button
            type="button"
            className="min-w-0 flex-1 truncate text-left text-xs font-semibold hover:underline"
            onClick={() => onOpen()}
          >
            {card.title}
          </button>
        ) : (
          <span className="min-w-0 flex-1 truncate text-xs font-semibold">{card.title}</span>
        )}
        {open && (
          <div className="flex shrink-0 items-center gap-0.5 opacity-0 transition-opacity group-focus-within:opacity-100 group-hover:opacity-100">
            {onActivity && (
              <button
                type="button"
                className={ICON_BUTTON}
                aria-label={t("funnel.card.newActivity")}
                title={t("funnel.card.newActivity")}
                onClick={onActivity}
              >
                <Plus className="h-3 w-3" />
              </button>
            )}
            {onOpen && (
              <button
                type="button"
                className={ICON_BUTTON}
                aria-label={t("funnel.card.openConversation")}
                title={t("funnel.card.openConversation")}
                onClick={() => onOpen("conversation")}
              >
                <ArrowUpRight className="h-3 w-3" />
              </button>
            )}
            {((canMove && others.length > 0) || onWin || onLost || canDelete) && (
              <DropdownMenu>
                <DropdownMenuTrigger asChild>
                  <button
                    type="button"
                    className={ICON_BUTTON}
                    aria-label={t("funnel.card.moveTo")}
                    title={t("funnel.card.moveTo")}
                  >
                    <ArrowLeftRight className="h-3 w-3" />
                  </button>
                </DropdownMenuTrigger>
                <DropdownMenuContent align="end">
                  {canMove && others.length > 0 && (
                    <>
                      <DropdownMenuLabel className="text-xs font-normal text-muted-foreground">
                        {t("funnel.card.moveTo")}
                      </DropdownMenuLabel>
                      {others.map((option) => (
                        <DropdownMenuItem key={option.id} onSelect={() => onMoveTo?.(option.id)}>
                          <span
                            className="mr-2 h-2 w-2 rounded-full"
                            style={{ backgroundColor: option.color ?? "hsl(var(--primary))" }}
                          />
                          {option.name}
                        </DropdownMenuItem>
                      ))}
                    </>
                  )}
                  {(onWin || onLost) && (
                    <>
                      {canMove && others.length > 0 && <DropdownMenuSeparator />}
                      {onWin && (
                        <DropdownMenuItem
                          className="text-emerald-600 focus:text-emerald-700"
                          onSelect={onWin}
                        >
                          Marcar como Ganho
                        </DropdownMenuItem>
                      )}
                      {onLost && (
                        <DropdownMenuItem
                          className="text-amber-600 focus:text-amber-700"
                          onSelect={onLost}
                        >
                          Marcar como Perdido
                        </DropdownMenuItem>
                      )}
                    </>
                  )}
                  {canDelete && (
                    <>
                      {((canMove && others.length > 0) || onWin || onLost) && (
                        <DropdownMenuSeparator />
                      )}
                      <DropdownMenuItem className="text-destructive" onSelect={onDelete}>
                        <Trash2 className="mr-2 h-3.5 w-3.5" />
                        {t("funnel.card.delete")}
                      </DropdownMenuItem>
                    </>
                  )}
                </DropdownMenuContent>
              </DropdownMenu>
            )}
          </div>
        )}
        {card.number != null && (
          <span className="shrink-0 text-[10px] text-muted-foreground">#{card.number}</span>
        )}
      </div>

      {(show.assignee || show.value) && (
        <div className="flex flex-wrap items-center gap-x-2">
          {show.assignee && (
            <span
              className={cn(
                "flex min-w-0 items-center gap-1 truncate",
                card.assigneeName ? "text-muted-foreground" : "text-amber-600 dark:text-amber-400",
              )}
            >
              <UserRound className="h-3 w-3 shrink-0" />
              {card.assigneeName ?? t("funnel.card.noAssignee")}
            </span>
          )}
          {show.value && (
            <span className="font-semibold tabular-nums">{formatCurrency(card.value)}</span>
          )}
        </div>
      )}
      {open && show.stage && stage && (
        <p className="text-muted-foreground">{`${stage.name} · ${stage.probability}%`}</p>
      )}
      {open && show.stageAge && (
        <p
          className={cn(
            "flex items-center gap-1 text-muted-foreground",
            card.stale && "font-medium text-amber-700 dark:text-amber-400",
          )}
        >
          <Clock className="h-3 w-3 shrink-0" />
          {card.stale && `${t("funnel.card.stale")} · `}
          {stageAge(card.stageEnteredAt)}
        </p>
      )}
      {open && show.noReply && noReply != null && (
        <p className="flex items-center gap-1 text-orange-600 dark:text-orange-400">
          <MessageCircleOff className="h-3 w-3 shrink-0" />
          {noReply === 0
            ? t("funnel.card.noReplyToday")
            : noReply === 1
              ? t("funnel.card.noReplyOne")
              : t("funnel.card.noReplyMany", { n: noReply })}
        </p>
      )}
      {open && show.temperature && temp && (
        <span
          className={cn(
            "inline-block rounded-full px-1.5 text-[10px] font-medium",
            TEMP_STYLE[temp],
          )}
        >
          {t(`funnel.temp.${temp}`)}
        </span>
      )}
      {!open && card.reason && <p className="line-clamp-2 text-muted-foreground">{card.reason}</p>}
      {!open && card.closedAt && (
        <p className="text-muted-foreground">
          {t("funnel.card.closedAt", {
            date: new Date(card.closedAt).toLocaleDateString("pt-BR"),
          })}
        </p>
      )}
      {!open && onReopen && (
        <div className="flex justify-end">
          <Button variant="ghost" size="sm" className="h-6 px-2 text-[11px]" onClick={onReopen}>
            <RotateCcw className="mr-1 h-3 w-3" />
            {t("funnel.reopen.action")}
          </Button>
        </div>
      )}
    </div>
  );
}
