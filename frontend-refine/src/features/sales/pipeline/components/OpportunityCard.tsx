"use client";

import {
  ArrowDown,
  ArrowUp,
  ChevronLeft,
  ChevronRight,
  Clock,
  MoreHorizontal,
  PanelRight,
  RotateCcw,
  Trash2,
  MessageCircleOff,
  Trophy,
  UserRound,
  XCircle,
} from "lucide-react";
import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import type { BoardCard } from "../types/pipeline.types";
import { formatCurrency } from "../schemas/pipeline.schema";
import { daysWithoutReply, stageAge, temperature } from "../utils/board";
import { Button } from "@/components/ui/button";
import { PersonAvatar } from "./PersonAvatar";
import { ALL_CARD_FIELDS, type CardFields } from "../utils/cardFields";
import { Card, CardContent, CardFooter, CardHeader, CardTitle } from "@/components/ui/card";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";

const TEMP_STYLE = {
  HOT: "bg-red-500/15 text-red-700 dark:text-red-400",
  WARM: "bg-amber-500/15 text-amber-700 dark:text-amber-400",
  COLD: "bg-sky-500/15 text-sky-700 dark:text-sky-400",
} as const;

export type StageOption = { id: string; name: string; probability: number };

type Props = {
  card: BoardCard;
  /** Etapas do funil, na ordem do quadro. */
  stages: StageOption[];
  canMove?: boolean;
  canWin?: boolean;
  canLose?: boolean;
  canDelete?: boolean;
  onMoveTo?: (stageId: string) => void;
  /** Subir ou descer na coluna; só quando a ordem é a manual. */
  onShift?: (step: -1 | 1) => void;
  onWin?: () => void;
  onLost?: () => void;
  onDelete?: () => void;
  onOpen?: () => void;
  onReopen?: () => void;
  /** O que aparece no cartão; sem ele, tudo. */
  fields?: CardFields;
};

export function OpportunityCard({
  card,
  stages,
  canMove = false,
  canWin = false,
  canLose = false,
  canDelete = false,
  onMoveTo,
  onShift,
  onWin,
  onLost,
  onDelete,
  onOpen,
  onReopen,
  fields: show = ALL_CARD_FIELDS,
}: Props) {
  const open = card.status === "OPEN";
  const index = stages.findIndex((stage) => stage.id === card.stageId);
  const stage = stages[index];
  const isLast = index === stages.length - 1;
  // Azul na primeira etapa até verde na última.
  const hue = Math.round(
    210 - 68 * (stages.length > 1 ? Math.max(0, index) / (stages.length - 1) : 1),
  );
  const accent = card.status === "LOST" ? "hsl(0 70% 45%)" : `hsl(${open ? hue : 142} 70% 45%)`;
  const conclude = isLast && (canWin || canLose);
  const temp = temperature(card.lastInboundAt);
  const noReply = daysWithoutReply(card);

  return (
    <Card
      className={cn(
        "group border-l-4 shadow-sm transition-shadow hover:shadow-md",
        card.stale && "ring-1 ring-amber-500",
      )}
      style={{ borderLeftColor: accent }}
    >
      <CardHeader className="flex flex-row items-center gap-1.5 space-y-0 px-2 pb-0 pt-1.5">
        {show.avatar && (
          <PersonAvatar name={card.contactName ?? card.title} className="h-6 w-6 text-[10px]" />
        )}
        <div className="min-w-0 flex-1">
          <CardTitle className="text-xs font-semibold leading-snug">
            {onOpen ? (
              <button
                type="button"
                className="line-clamp-1 text-left hover:underline"
                onClick={onOpen}
              >
                {card.title}
              </button>
            ) : (
              <span className="line-clamp-1">{card.title}</span>
            )}
          </CardTitle>
          {card.contactName && card.contactName !== card.title && (
            <p className="truncate text-xs text-muted-foreground">{card.contactName}</p>
          )}
        </div>
        {card.number != null && (
          <span className="shrink-0 text-xs text-muted-foreground">#{card.number}</span>
        )}
      </CardHeader>
      <CardContent className="space-y-0.5 px-2 pb-1.5 pt-1 text-[11px] [&_.text-xs]:text-[11px]">
        <div className="flex flex-wrap items-center gap-x-3 gap-y-0.5 text-xs">
          {show.assignee && (
            <span
              className={cn(
                "flex items-center gap-1",
                card.assigneeName ? "text-muted-foreground" : "text-amber-600 dark:text-amber-400",
              )}
            >
              <UserRound className="h-3 w-3" />
              {card.assigneeName ?? t("funnel.card.noAssignee")}
            </span>
          )}
          {show.value && (
            <span className="font-semibold tabular-nums">{formatCurrency(card.value)}</span>
          )}
        </div>
        {open && show.stage && stage && (
          <p className="text-xs text-muted-foreground">{`${stage.name} · ${stage.probability}%`}</p>
        )}
        {open && show.stageAge && (
          <p
            className={cn(
              "flex items-center gap-1 text-xs text-muted-foreground",
              card.stale && "font-medium text-amber-700 dark:text-amber-400",
            )}
          >
            <Clock className="h-3 w-3" />
            {card.stale && `${t("funnel.card.stale")} · `}
            {stageAge(card.stageEnteredAt)}
          </p>
        )}
        {open && show.noReply && noReply != null && (
          <p className="flex items-center gap-1 text-xs text-orange-600 dark:text-orange-400">
            <MessageCircleOff className="h-3 w-3" />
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
        {!open && card.reason && (
          <p className="line-clamp-2 text-xs text-muted-foreground">{card.reason}</p>
        )}
        {!open && card.closedAt && (
          <p className="text-xs text-muted-foreground">
            {t("funnel.card.closedAt", {
              date: new Date(card.closedAt).toLocaleDateString("pt-BR"),
            })}
          </p>
        )}
      </CardContent>
      {open && (
        <CardFooter className="items-center justify-between gap-1 p-1 pt-0 lg:hidden lg:focus-within:flex lg:group-hover:flex">
          <Button
            variant="ghost"
            size="icon"
            className="h-7 w-7"
            disabled={!canMove || index <= 0}
            aria-label={t("funnel.card.back")}
            onClick={() => onMoveTo?.(stages[index - 1].id)}
          >
            <ChevronLeft className="h-4 w-4" />
          </Button>

          {(canMove || conclude || canLose || canDelete || onOpen) && (
            <DropdownMenu>
              <DropdownMenuTrigger asChild>
                {conclude ? (
                  <Button variant="outline" size="sm" className="h-7 text-xs">
                    {t("funnel.card.conclude")}
                  </Button>
                ) : (
                  <Button
                    variant="ghost"
                    size="icon"
                    className="h-7 w-7"
                    aria-label={t("funnel.card.more")}
                  >
                    <MoreHorizontal className="h-4 w-4" />
                  </Button>
                )}
              </DropdownMenuTrigger>
              <DropdownMenuContent align="center">
                {onOpen && (
                  <DropdownMenuItem onClick={onOpen}>
                    <PanelRight className="mr-2 h-4 w-4" />
                    {t("funnel.card.open")}
                  </DropdownMenuItem>
                )}
                {isLast && canWin && (
                  <DropdownMenuItem onClick={onWin}>
                    <Trophy className="mr-2 h-4 w-4 text-emerald-600" />
                    {t("funnel.card.win")}
                  </DropdownMenuItem>
                )}
                {canLose && (
                  <DropdownMenuItem onClick={onLost}>
                    <XCircle className="mr-2 h-4 w-4 text-red-600" />
                    {t("funnel.card.lose")}
                  </DropdownMenuItem>
                )}
                {canDelete && (
                  <DropdownMenuItem onClick={onDelete} className="text-destructive">
                    <Trash2 className="mr-2 h-4 w-4" />
                    {t("funnel.card.delete")}
                  </DropdownMenuItem>
                )}
                {canMove && (
                  <>
                    {onShift && (
                      <>
                        <DropdownMenuItem onClick={() => onShift(-1)}>
                          <ArrowUp className="mr-2 h-4 w-4" />
                          {t("funnel.card.up")}
                        </DropdownMenuItem>
                        <DropdownMenuItem onClick={() => onShift(1)}>
                          <ArrowDown className="mr-2 h-4 w-4" />
                          {t("funnel.card.down")}
                        </DropdownMenuItem>
                      </>
                    )}
                    <DropdownMenuSeparator />
                    <DropdownMenuLabel>{t("funnel.card.moveTo")}</DropdownMenuLabel>
                    {stages
                      .filter((option) => option.id !== card.stageId)
                      .map((option) => (
                        <DropdownMenuItem key={option.id} onClick={() => onMoveTo?.(option.id)}>
                          {option.name}
                        </DropdownMenuItem>
                      ))}
                  </>
                )}
              </DropdownMenuContent>
            </DropdownMenu>
          )}

          <Button
            variant="ghost"
            size="icon"
            className="h-7 w-7"
            disabled={!canMove || isLast}
            aria-label={t("funnel.card.forward")}
            onClick={() => onMoveTo?.(stages[index + 1].id)}
          >
            <ChevronRight className="h-4 w-4" />
          </Button>
        </CardFooter>
      )}
      {!open && (onOpen || onReopen) && (
        <CardFooter className="justify-end gap-1 p-1.5 pt-0">
          {onOpen && (
            <Button variant="ghost" size="sm" className="h-7 text-xs" onClick={onOpen}>
              {t("funnel.card.open")}
            </Button>
          )}
          {onReopen && (
            <Button variant="ghost" size="sm" className="h-7 text-xs" onClick={onReopen}>
              <RotateCcw className="mr-1 h-3 w-3" />
              {t("funnel.reopen.action")}
            </Button>
          )}
        </CardFooter>
      )}
    </Card>
  );
}
