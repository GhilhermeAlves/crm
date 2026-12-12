import type { Board, BoardCard, BoardColumn } from "@/features/sales/pipeline/types/pipeline.types";

export function card(id: string, extra: Partial<BoardCard> = {}): BoardCard {
  return {
    id,
    number: 12,
    title: `Oportunidade ${id}`,
    value: 100,
    status: "OPEN",
    stageId: "s1",
    contactId: "contact-1",
    contactName: "Ana Souza",
    assignedTo: null,
    assigneeName: null,
    expectedCloseDate: null,
    stageEnteredAt: "2026-12-01T10:00:00",
    closedAt: null,
    createdAt: "2026-12-01T10:00:00",
    stale: false,
    reason: null,
    ...extra,
  };
}

export function column(
  key: string,
  cards: BoardCard[] = [],
  extra: Partial<BoardColumn> = {},
): BoardColumn {
  return {
    key,
    stageId: key,
    name: `Etapa ${key}`,
    color: null,
    probability: 10,
    total: cards.length,
    value: cards.reduce((sum, c) => sum + (c.value ?? 0), 0),
    stale: cards.filter((c) => c.stale).length,
    cards,
    ...extra,
  };
}

export function board(first: BoardCard[] = [], second: BoardCard[] = []): Board {
  return { columns: [column("s1", first), column("s2", second), column("WON"), column("LOST")] };
}
