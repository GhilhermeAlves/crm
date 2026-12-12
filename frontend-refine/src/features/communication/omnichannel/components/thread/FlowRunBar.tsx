"use client";

import { Loader2, Workflow } from "lucide-react";
import { Button } from "@/components/ui/button";
import { formatEventDate } from "../../utils/messageDates";
import { useConversationFlow, useStopFlow } from "../../hooks/useFlows";

/** Faixa do fluxo em andamento: em que passo está, quando sai o próximo e o botão de parar. */
export function FlowRunBar({
  conversationId,
  canStop,
}: {
  conversationId: string;
  canStop: boolean;
}) {
  const { data: run } = useConversationFlow(conversationId);
  const stop = useStopFlow(conversationId);
  if (!run) return null;
  return (
    <div
      role="status"
      className="mx-2 mb-2 flex items-center gap-2 rounded-lg border border-primary/30 bg-primary/5 px-3 py-2 text-xs"
    >
      <Workflow className="h-4 w-4 shrink-0 text-primary" />
      <span className="min-w-0 flex-1">
        <span className="font-medium">Fluxo {run.flowName}</span> em andamento: passo {run.step} de{" "}
        {run.totalSteps}
        {run.nextRunAt && (
          <span className="text-muted-foreground"> · próximo {formatEventDate(run.nextRunAt)}</span>
        )}
      </span>
      {canStop && (
        <Button
          size="sm"
          variant="outline"
          className="h-7 shrink-0"
          disabled={stop.isPending}
          onClick={() => stop.mutate()}
        >
          {stop.isPending && <Loader2 className="mr-1 h-3.5 w-3.5 animate-spin" />}
          Parar
        </Button>
      )}
    </div>
  );
}
