import { t } from "@/i18n";
import type { Board, BoardCard } from "../types/pipeline.types";

const DAY_MS = 86_400_000;

export function isStageColumn(key: string): boolean {
  return key !== "WON" && key !== "LOST";
}

/** Quadro com o cartão já no destino, logo abaixo de afterId (ou no topo), e os totais acertados. */
export function moveCard(board: Board, cardId: string, toKey: string, afterId?: string): Board {
  const from = board.columns.find((column) => column.cards.some((card) => card.id === cardId));
  const card = from?.cards.find((c) => c.id === cardId);
  if (!from || !card) return board;
  const sameColumn = from.key === toKey;
  const moved: BoardCard = sameColumn
    ? card
    : { ...card, stageId: toKey, stageEnteredAt: new Date().toISOString(), stale: false };
  return {
    columns: board.columns.map((column) => {
      if (column.key !== from.key && column.key !== toKey) return column;
      const cards = column.cards.filter((c) => c.id !== cardId);
      const delta = sameColumn ? 0 : column.key === toKey ? 1 : -1;
      if (column.key === toKey)
        cards.splice(cards.findIndex((c) => c.id === afterId) + 1, 0, moved);
      return {
        ...column,
        cards,
        total: column.total + delta,
        value: column.value + delta * (card.value ?? 0),
        stale: column.stale - (delta < 0 && card.stale ? 1 : 0),
      };
    }),
  };
}

/** Cartão que fica acima ao subir (-1) ou descer (1) um lugar. null = já está na ponta. */
export function shiftTarget(
  cards: BoardCard[],
  cardId: string,
  step: -1 | 1,
): { afterId?: string } | null {
  const index = cards.findIndex((card) => card.id === cardId);
  const next = index + step;
  if (index < 0 || next < 0 || next >= cards.length) return null;
  return { afterId: step === 1 ? cards[next].id : cards[next - 1]?.id };
}

export function daysSince(value: string, now = new Date()): number {
  return Math.max(0, Math.floor((now.getTime() - new Date(value).getTime()) / DAY_MS));
}

export function stageAge(value: string, now = new Date()): string {
  const days = daysSince(value, now);
  if (days === 0) return t("funnel.age.today");
  return days === 1 ? t("funnel.age.one") : t("funnel.age.many", { n: days });
}

export type Temperature = "HOT" | "WARM" | "COLD";

/** Quente se o cliente falou até 1 dia atrás, morno até 7, frio depois; sem conversa, nada. */
export function temperature(
  lastInboundAt: string | null | undefined,
  now = new Date(),
): Temperature | null {
  if (!lastInboundAt) return null;
  const days = daysSince(lastInboundAt, now);
  return days <= 1 ? "HOT" : days <= 7 ? "WARM" : "COLD";
}

/** Falamos por último e o cliente não respondeu: há quantos dias (0 = hoje). */
export function daysWithoutReply(
  card: { lastInboundAt?: string | null; lastOutboundAt?: string | null },
  now = new Date(),
): number | null {
  if (!card.lastOutboundAt) return null;
  if (card.lastInboundAt && Date.parse(card.lastInboundAt) >= Date.parse(card.lastOutboundAt))
    return null;
  return daysSince(card.lastOutboundAt, now);
}
