/** Passo do fluxo: só os campos do tipo valem (o servidor limpa o resto). */
export type FlowStepType =
  "MESSAGE" | "WAIT" | "QUEUE" | "ASSIGN" | "RETURN_TO_AI" | "RESOLVE" | "HTTP_REQUEST";

export type FlowStep = {
  type: FlowStepType;
  text?: string | null;
  minutes?: number | null;
  queueId?: string | null;
  userId?: string | null;
  /** HTTP_REQUEST: conexão de Integrações e onde guardar a resposta ({{variavel.<saveAs>.*}}). */
  connectionId?: string | null;
  saveAs?: string | null;
};

export type Flow = { id: string; name: string; stopOnReply: boolean; steps: FlowStep[] };

export type FlowRequest = Omit<Flow, "id">;

/** Fluxo rodando na conversa. */
export type FlowRun = {
  id: string;
  flowName: string;
  step: number;
  totalSteps: number;
  nextRunAt: string | null;
  startedByName: string | null;
};
