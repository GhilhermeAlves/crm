import { t } from "@/i18n";
import { Bot, Workflow } from "lucide-react";
import { MESSAGE_ORIGIN_LABELS } from "../../types/omnichannel.types";
import { parseServerDate } from "../../utils/messageDates";

type AutomaticOrigin = "AI" | "FLOW";

type Props = {
  origin: AutomaticOrigin;
  at: string;
};

function formatMarkerDate(value: string): string {
  return parseServerDate(value).toLocaleString("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
}

/** Linha "Atendimento · 09/12/2026, 18:04" antes de um bloco de mensagens automáticas. */
export function OriginMarker({ origin, at }: Props) {
  return (
    <div className="flex items-center gap-2 py-1 text-[11px] text-muted-foreground">
      <span className="h-px flex-1 bg-border" aria-hidden />
      <span>{t("conv.event.auto", { date: formatMarkerDate(at) })}</span>
      <OriginTag origin={origin} />
      <span className="h-px flex-1 bg-border" aria-hidden />
    </div>
  );
}

/** Etiqueta do assistente ou do chatbot para bolhas de mensagens automáticas. */
export function OriginTag({ origin }: { origin: AutomaticOrigin }) {
  const Icon = origin === "AI" ? Bot : Workflow;
  return (
    <span className="inline-flex items-center gap-1 rounded-full bg-violet-100 px-1.5 py-0.5 text-[10px] font-semibold uppercase tracking-wide text-violet-700 dark:bg-violet-500/15 dark:text-violet-300">
      <Icon className="h-3 w-3" aria-hidden />
      {MESSAGE_ORIGIN_LABELS[origin]}
    </span>
  );
}
