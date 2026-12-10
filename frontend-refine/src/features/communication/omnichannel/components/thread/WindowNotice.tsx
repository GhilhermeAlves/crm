import { Clock3 } from "lucide-react";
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
export function WindowNotice({ window }: { window: MessageWindow }) {
  const status = windowStatus(window, useNow());
  return (
    status && (
      <p
        role="status"
        data-state={status.state}
        className={cn("flex items-center gap-2 border-t px-4 py-1.5 text-xs", COLORS[status.state])}
      >
        <Clock3 className="h-3.5 w-3.5 shrink-0" aria-hidden />
        {status.text}
      </p>
    )
  );
}
