"use client";

import { CheckCircle2, CircleAlert } from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { useSetAgentStatus } from "../hooks/useAgents";
import type { AgentChannel, AgentProfile } from "../types/agents.types";

type Props = {
  agent: AgentProfile | null;
  channels: AgentChannel[];
  onOpenChange: (open: boolean) => void;
  /** "Resolver" dos números vinculados: abre o modal de vincular para desvincular. */
  onUnlink?: () => void;
};

/**
 * Modal "Desligar o Agente de IA": o mesmo caminho do Ligar, ao contrário. Mostra os
 * números ainda vinculados (com Resolver para desvincular) e o agente padrão não
 * pode ser desligado.
 */
export function DeactivationDialog({ agent, channels, onOpenChange, onUnlink }: Props) {
  const setStatus = useSetAgentStatus();
  const linked = agent
    ? channels.filter((c) => c.type === "WHATSAPP" && c.agentProfileId === agent.id)
    : [];
  const isDefault = !!agent?.isDefault;

  return (
    <Dialog open={!!agent} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[90vh] w-[95vw] max-w-lg overflow-y-auto overflow-x-hidden">
        <DialogHeader>
          <DialogTitle>Desligar o Agente de IA</DialogTitle>
          <DialogDescription>
            {`${agent?.name ?? "O agente"} para de responder sozinho. As conversas dos números dele passam para o agente padrão ou para a equipe.`}
          </DialogDescription>
        </DialogHeader>

        <section className="space-y-2 rounded-lg border p-3">
          <h3 className="text-sm font-semibold">Antes de desligar</h3>
          <ul className="space-y-1.5">
            <li className="flex items-start gap-2 text-sm">
              {isDefault ? (
                <CircleAlert className="mt-0.5 h-4 w-4 shrink-0 text-amber-600" />
              ) : (
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />
              )}
              <span className={isDefault ? "" : "text-muted-foreground line-through"}>
                {isDefault
                  ? "É o agente padrão: torne outro agente padrão antes de desligar este"
                  : "Não é o agente padrão"}
              </span>
            </li>
            <li className="flex items-start gap-2 text-sm">
              {linked.length > 0 ? (
                <CircleAlert className="mt-0.5 h-4 w-4 shrink-0 text-amber-600" />
              ) : (
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />
              )}
              <span className={linked.length > 0 ? "" : "text-muted-foreground line-through"}>
                {linked.length > 0
                  ? `Desvincule os números deste agente (${linked.map((c) => c.name).join(", ")})`
                  : "Nenhum número vinculado a este agente"}
              </span>
              {linked.length > 0 && onUnlink && (
                <button
                  type="button"
                  className="ml-auto shrink-0 text-xs font-medium text-primary hover:underline"
                  onClick={onUnlink}
                >
                  Resolver
                </button>
              )}
            </li>
          </ul>
          {linked.length > 0 && (
            <p className="text-xs text-muted-foreground">
              Não impede de desligar: sem desvincular, o número passa a usar o agente padrão.
            </p>
          )}
        </section>

        <DialogFooter>
          <Button variant="outline" onClick={() => onOpenChange(false)}>
            Cancelar
          </Button>
          <Button
            variant="destructive"
            disabled={!agent || isDefault || setStatus.isPending}
            onClick={() =>
              agent &&
              setStatus.mutate(
                { id: agent.id, status: "PAUSADO" },
                { onSuccess: () => onOpenChange(false) },
              )
            }
          >
            Desligar
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
