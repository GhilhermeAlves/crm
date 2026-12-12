import { Loader2 } from "lucide-react";
import { LionIcon } from "@/components/brand/LionIcon";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { useConversationSummary } from "@/features/automation/ai/hooks/useAi";

/** Resumo da conversa sob pedido: nada é gravado, cada clique gera um novo. */
export function AiTab({ conversationId }: { conversationId: string }) {
  const summary = useConversationSummary();
  const result = summary.data?.conversationId === conversationId ? summary.data : undefined;
  const lines = result?.summary
    ?.split("\n")
    .map((line) => line.replace(/^\s*[-•*]\s*/, "").trim())
    .filter(Boolean);

  return (
    <section aria-label={t("ai.summary.title")} className="space-y-3">
      <h3 className="text-sm font-semibold">{t("ai.summary.title")}</h3>
      {!result && <p className="text-sm text-muted-foreground">{t("ai.summary.hint")}</p>}
      {result && !lines?.length && (
        <p className="text-sm text-muted-foreground">{t("ai.summary.empty")}</p>
      )}
      {lines && lines.length > 0 && (
        <div className="space-y-2 rounded-xl border bg-muted/40 p-3">
          <ul className="list-disc space-y-1.5 pl-4 text-sm">
            {lines.map((line, i) => (
              <li key={i}>{line}</li>
            ))}
          </ul>
          <p className="text-xs text-muted-foreground">
            {t("ai.summary.note", { n: result!.messageCount })}
          </p>
        </div>
      )}
      <Button
        type="button"
        variant={result ? "outline" : "default"}
        size="sm"
        className="w-full"
        disabled={summary.isPending}
        onClick={() => summary.mutate(conversationId)}
      >
        {summary.isPending ? (
          <Loader2 className="h-4 w-4 animate-spin" />
        ) : (
          <LionIcon className="h-4 w-4" />
        )}
        {result ? t("ai.summary.again") : t("ai.summary.make")}
      </Button>
    </section>
  );
}
