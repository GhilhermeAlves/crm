import { t } from "@/i18n";
import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

type Props = {
  mine: number;
  queue: number;
  withAi: number;
  /** Ações do cabeçalho (pausa, nova conversa). */
  actions?: ReactNode;
  /** Troca de canal, ao lado do resumo. */
  channels?: ReactNode;
};

/** Título e resumo "X suas · Y aguardando · Z com o assistente". */
export function InboxHeader({ mine, queue, withAi, actions, channels }: Props) {
  return (
    <div className="space-y-2 px-3 pb-3 pt-3">
      <div className="flex items-center justify-between gap-2">
        <h2 className="text-xl font-bold tracking-tight">{t("inbox.title")}</h2>
        {actions}
      </div>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="text-xs text-muted-foreground" data-testid="inbox-summary">
          <span>{t("inbox.summary.mine", { n: mine })}</span>
          <span aria-hidden> · </span>
          <span className={cn(queue > 0 && "font-medium text-orange-600 dark:text-orange-400")}>
            {t("inbox.summary.queue", { n: queue })}
          </span>
          <span aria-hidden> · </span>
          <span>{t("inbox.summary.ai", { n: withAi })}</span>
        </p>
        {channels}
      </div>
    </div>
  );
}
