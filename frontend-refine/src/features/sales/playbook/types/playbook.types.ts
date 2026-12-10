export type PlaybookItemKind = "QUESTION" | "STEP" | "OBJECTION" | "CASE" | "OFFER";

/** Sem id, o item ainda não foi gravado. */
export type PlaybookItem = {
  id: string | null;
  kind: PlaybookItemKind;
  /** Só perguntas e passos são de uma etapa. */
  stageId: string | null;
  /** O que o cliente diz (objeção) ou o nome do caso ou da oferta. */
  title: string | null;
  body: string;
  required: boolean;
  startsOn: string | null;
  endsOn: string | null;
};

export type Playbook = { version: number; items: PlaybookItem[] };

export type GuideStep = {
  id: string;
  text: string;
  required: boolean;
  done: boolean;
  doneBy: string | null;
  doneAt: string | null;
};

/** O que o manual diz para a oportunidade agora. */
export type SalesGuide = {
  stageName: string | null;
  open: boolean;
  steps: GuideStep[];
  items: PlaybookItem[];
};
