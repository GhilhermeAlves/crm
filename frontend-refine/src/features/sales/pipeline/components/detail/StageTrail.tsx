"use client";

import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import { stageAge } from "../../utils/board";
import type { OpportunityDetails } from "../../types/pipeline.types";

type Props = {
  details: OpportunityDetails;
  /** Ausente = só leitura. */
  onMove?: (stageId: string) => void;
  disabled?: boolean;
};

/** Etapas do funil na ordem, com a atual destacada. */
export function StageTrail({ details, onMove, disabled }: Props) {
  const { opportunity, stages, summary } = details;
  const current = stages.findIndex((stage) => stage.id === opportunity.stageId);
  return (
    <ol className="flex gap-1 overflow-x-auto pb-1" aria-label={t("funnel.detail.trail")}>
      {stages.map((stage, index) => (
        <li key={stage.id} className="min-w-28 flex-1">
          <button
            type="button"
            className={cn(
              "h-full w-full rounded-md border px-2 py-1.5 text-left text-xs disabled:cursor-default",
              index < current && "bg-muted",
              index === current && "border-primary bg-primary/10 font-medium",
              onMove && index !== current && "hover:bg-accent",
            )}
            aria-current={index === current ? "step" : undefined}
            disabled={!onMove || disabled || index === current}
            onClick={() => onMove?.(stage.id)}
          >
            <span className="block truncate">{stage.name}</span>
            <span className="block text-muted-foreground">
              {index === current ? stageAge(summary.stageEnteredAt) : `${stage.probability}%`}
            </span>
          </button>
        </li>
      ))}
    </ol>
  );
}
