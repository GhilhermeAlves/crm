"use client";

import { Lock } from "lucide-react";
import { cn } from "@/lib/utils";
import { useAiWallet } from "../hooks/useAi";

/** As três ajudas de IA do pipeline, cobertas pelo "Teto da IA do pipeline". */
export const PIPELINE_AI_HELPS = [
  "Próximo passo da oportunidade",
  "Rascunho do playbook",
  "Ajuste do playbook por instrução",
] as const;

/**
 * Aviso de bloqueio das ajudas de IA do pipeline: aparece quando o teto está em
 * R$ 0,00 ou já foi consumido no mês (o backend responde 429 nesses casos).
 */
export function AiPipelineLimitNotice({ className }: { className?: string }) {
  const { data } = useAiWallet(true);
  if (!data?.pipelineBlocked) return null;
  return (
    <div
      role="status"
      className={cn(
        "rounded-lg border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900 dark:border-amber-700 dark:bg-amber-950/40 dark:text-amber-200",
        className,
      )}
    >
      <p className="flex items-center gap-1.5 font-semibold">
        <Lock className="h-4 w-4" />
        IA do pipeline bloqueada
      </p>
      <p className="mt-1 text-xs">
        O teto da IA do pipeline está zerado ou já foi usado neste mês. Ajudas pausadas:
      </p>
      <ul className="mt-1 list-inside list-disc text-xs">
        {PIPELINE_AI_HELPS.map((help) => (
          <li key={help}>{help}</li>
        ))}
      </ul>
    </div>
  );
}

/** true quando as ajudas de IA do pipeline estão bloqueadas pelo teto. */
export function usePipelineAiBlocked(): boolean {
  const { data } = useAiWallet(true);
  return !!data?.pipelineBlocked;
}
