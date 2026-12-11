import type { Playbook, PlaybookItem, PlaybookItemKind } from "../types/playbook.types";

/** Item na tela: a chave acompanha o item mesmo antes de ele ter id. */
export type DraftItem = PlaybookItem & { key: string };

/** "2026-12-31" → "31/12/2026". */
export const formatDay = (day: string): string => day.split("-").reverse().join("/");

export const toDraft = (playbook: Playbook): DraftItem[] =>
  playbook.items.map((item) => ({ ...item, key: item.id as string }));

export const toPlaybook = (version: number, items: DraftItem[]): Playbook => ({
  version,
  items: items.map(({ key: _key, ...item }) => item),
});

export const emptyItem = (
  key: string,
  kind: PlaybookItemKind,
  stageId: string | null,
): DraftItem => ({
  key,
  id: null,
  kind,
  stageId,
  title: null,
  body: "",
  required: kind === "STEP",
  startsOn: null,
  endsOn: null,
});

/** hoje no formato "2026-12-10", no horário da pessoa. */
export function localDay(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

export const isExpired = (item: PlaybookItem, today: string): boolean =>
  item.kind === "OFFER" && !!item.endsOn && item.endsOn < today;
