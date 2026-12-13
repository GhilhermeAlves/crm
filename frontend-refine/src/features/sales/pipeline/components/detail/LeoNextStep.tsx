"use client";

import Link from "next/link";
import { Copy, RotateCcw } from "lucide-react";
import { toast } from "sonner";
import { t } from "@/i18n";
import { LionIcon } from "@/components/brand/LionIcon";
import { Button } from "@/components/ui/button";
import { useNextStep } from "../../hooks/useLeo";
import {
  AiPipelineLimitNotice,
  usePipelineAiBlocked,
} from "@/features/automation/ai/components/AiPipelineLimitNotice";

type Props = { companyId: string | null; opportunityId: string; pipelineId: string };

/** Aba "Léo" do negócio: sugestão do próximo passo, a partir da documentação do pipeline. */
export function LeoNextStep({ companyId, opportunityId }: Props) {
  const next = useNextStep(companyId, opportunityId);
  const result = next.data;
  const aiBlocked = usePipelineAiBlocked();

  return (
    <div className="space-y-3">
      <p className="text-sm text-muted-foreground">{t("leo.nextStepHint")}</p>
      <AiPipelineLimitNotice />
      <Button size="sm" onClick={() => next.mutate()} disabled={next.isPending || aiBlocked}>
        {result ? <RotateCcw className="mr-2 h-4 w-4" /> : <LionIcon className="mr-2 h-4 w-4" />}
        {result ? t("leo.nextStepAgain") : t("leo.nextStep")}
      </Button>
      {next.isPending && (
        <p role="status" className="text-sm text-muted-foreground">
          {t("leo.thinking")}
        </p>
      )}
      {next.isError && (
        <p role="alert" className="text-sm text-destructive">
          {t("leo.error")}
        </p>
      )}
      {result && !next.isPending && (
        <div className="space-y-2 rounded-lg border bg-muted/30 p-3">
          <p className="whitespace-pre-wrap text-sm">{result.suggestion}</p>
          <div className="flex flex-wrap items-center gap-2">
            <Button
              variant="ghost"
              size="sm"
              className="h-7 px-2 text-xs"
              onClick={() =>
                navigator.clipboard
                  .writeText(result.suggestion)
                  .then(() => toast.success(t("leo.copied")))
                  .catch(() => undefined)
              }
            >
              <Copy className="mr-1 h-3 w-3" />
              {t("leo.copy")}
            </Button>
          </div>
          {!result.usedGuide && (
            <p className="text-xs text-amber-700 dark:text-amber-400">
              {t("leo.noGuide")}{" "}
              <Link className="underline" href="/central-vendas">
                {t("leo.writeGuide")}
              </Link>
            </p>
          )}
        </div>
      )}
    </div>
  );
}
