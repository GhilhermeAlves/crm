import { Clock3 } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";
import { useNow } from "../../hooks/useOmnichannel";
import type { MessageWindow } from "../../types/omnichannel.types";
import { windowStatus, type WindowState } from "../../utils/window";

const COLORS: Record<WindowState, string> = {
  open: "text-muted-foreground",
  closing: "bg-orange-50 text-orange-800 dark:bg-orange-950/30 dark:text-orange-300",
  closed: "bg-red-50 text-red-800 dark:bg-red-950/30 dark:text-red-300",
};

/** Aviso da janela de 24h, logo acima do campo de mensagem. */
export function WindowNotice({
  window,
  onUseTemplate,
}: {
  window: MessageWindow;
  /** Sem ele, o botão de modelo aprovado não aparece. */
  onUseTemplate?: () => void;
}) {
  const status = windowStatus(window, useNow());
  return (
    status && (
      <div
        className={cn(
          "flex items-center justify-between gap-2 border-t px-4 py-1.5 text-xs",
          COLORS[status.state],
        )}
      >
        <p role="status" data-state={status.state} className="flex items-center gap-2">
          <Clock3 className="h-3.5 w-3.5 shrink-0" aria-hidden />
          {status.text}
        </p>
        {onUseTemplate && (
          <Button
            type="button"
            variant="outline"
            size="sm"
            className="h-7 shrink-0 text-xs text-foreground"
            onClick={onUseTemplate}
          >
            {t("template.use")}
          </Button>
        )}
      </div>
    )
  );
}
