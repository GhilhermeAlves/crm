import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

type Props = {
  mine: number;
  queue: number;
  withAi: number;
  /** Ações do cabeçalho (ex.: troca de canal). */
  actions?: ReactNode;
};

/** Título "Caixa de entrada" e resumo "X com você · Y na fila · Z com a IA". */
export function InboxHeader({ mine, queue, withAi, actions }: Props) {
  return (
    <div className="space-y-1 px-3 pb-2 pt-3">
      <div className="flex items-center justify-between gap-2">
        <h2 className="text-base font-semibold">Caixa de entrada</h2>
        {actions}
      </div>
      <p className="text-xs text-muted-foreground" data-testid="inbox-summary">
        <span>{mine} com você</span>
        <span aria-hidden> · </span>
        <span className={cn(queue > 0 && "font-medium text-orange-600 dark:text-orange-400")}>
          {queue} na fila
        </span>
        <span aria-hidden> · </span>
        <span>{withAi} com a IA</span>
      </p>
    </div>
  );
}
