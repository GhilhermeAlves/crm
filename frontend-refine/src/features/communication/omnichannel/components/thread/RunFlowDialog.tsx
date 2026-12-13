"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { useFlows, useStartFlow } from "../../hooks/useFlows";
import { STEP_LABELS, waitLabel } from "../FlowsCard";

/** Escolher o fluxo e iniciar na conversa. */
export function RunFlowDialog({
  conversationId,
  open,
  onOpenChange,
}: {
  conversationId: string;
  open: boolean;
  onOpenChange: (open: boolean) => void;
}) {
  const { data: flows = [], isLoading } = useFlows(open);
  const start = useStartFlow(conversationId);
  const [flowId, setFlowId] = useState<string | null>(null);
  const chosen = flows.find((f) => f.id === flowId);

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-[460px]">
        <DialogHeader>
          <DialogTitle>Executar fluxo</DialogTitle>
        </DialogHeader>
        {isLoading ? (
          <p className="text-sm text-muted-foreground">Carregando…</p>
        ) : flows.length === 0 ? (
          <p className="text-sm text-muted-foreground">
            Nenhum fluxo cadastrado. Crie em Configurações › Atendimento.
          </p>
        ) : (
          <div className="space-y-2" role="radiogroup" aria-label="Fluxos">
            {flows.map((f) => (
              <label
                key={f.id}
                className="flex cursor-pointer items-start gap-2 rounded-lg border p-3 text-sm has-[:checked]:border-primary has-[:checked]:bg-primary/5"
              >
                <input
                  type="radio"
                  name="flow"
                  className="mt-1"
                  checked={flowId === f.id}
                  onChange={() => setFlowId(f.id)}
                />
                <span className="min-w-0">
                  <span className="block font-medium">{f.name}</span>
                  <span className="block text-xs text-muted-foreground">
                    {f.steps
                      .map((s) =>
                        s.type === "WAIT"
                          ? `Esperar ${waitLabel(s.minutes ?? 0)}`
                          : STEP_LABELS[s.type],
                      )
                      .join(" → ")}
                  </span>
                </span>
              </label>
            ))}
          </div>
        )}
        {chosen?.stopOnReply && (
          <p className="text-xs text-muted-foreground">Para sozinho se o cliente responder.</p>
        )}
        <DialogFooter>
          <Button variant="outline" onClick={() => onOpenChange(false)}>
            Cancelar
          </Button>
          <Button
            disabled={!flowId || start.isPending}
            onClick={() =>
              flowId &&
              start.mutate(flowId, {
                onSuccess: () => {
                  setFlowId(null);
                  onOpenChange(false);
                },
              })
            }
          >
            Iniciar
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
