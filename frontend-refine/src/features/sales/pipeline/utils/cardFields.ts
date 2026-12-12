/** Informações que o cartão do negócio pode mostrar. */
export const CARD_FIELDS = [
  "avatar",
  "assignee",
  "value",
  "stage",
  "stageAge",
  "noReply",
  "temperature",
] as const;

export type CardField = (typeof CARD_FIELDS)[number];
export type CardFields = Record<CardField, boolean>;

/** A etapa já está no topo da coluna: começa desligada. */
export const ALL_CARD_FIELDS: CardFields = Object.fromEntries(
  CARD_FIELDS.map((field) => [field, field !== "stage"]),
) as CardFields;

const key = (pipelineId: string) => `crm.pipeline.cardFields.${pipelineId}`;

/** Ficam neste navegador, por pipeline; campo que não estiver salvo segue o padrão. */
export function loadCardFields(pipelineId: string): CardFields {
  try {
    const saved = JSON.parse(window.localStorage.getItem(key(pipelineId)) ?? "{}");
    return Object.fromEntries(
      CARD_FIELDS.map((field) => [field, saved?.[field] ?? ALL_CARD_FIELDS[field]]),
    ) as CardFields;
  } catch {
    return { ...ALL_CARD_FIELDS };
  }
}

export function saveCardFields(pipelineId: string, fields: CardFields) {
  try {
    window.localStorage.setItem(key(pipelineId), JSON.stringify(fields));
  } catch {
    // Sem espaço ou bloqueado: vale só até recarregar.
  }
}
