"use client";

import { CheckCircle2, CircleAlert, Lightbulb } from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Skeleton } from "@/components/ui/skeleton";
import { useAgentReadiness, useSetAgentStatus } from "../hooks/useAgents";
import type { AgentProfile, ReadinessItem } from "../types/agents.types";

type Props = {
  agent: AgentProfile | null;
  onOpenChange: (open: boolean) => void;
  /** Ação de um item pendente (ex.: abrir a aba certa). */
  onResolve?: (code: string) => void;
};

function Item({ item, onResolve }: { item: ReadinessItem; onResolve?: (code: string) => void }) {
  return (
    <li className="flex items-start gap-2 text-sm">
      {item.ok ? (
        <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />
      ) : (
        <CircleAlert className="mt-0.5 h-4 w-4 shrink-0 text-amber-600" />
      )}
      <span className={item.ok ? "text-muted-foreground line-through" : ""}>{item.label}</span>
      {!item.ok && onResolve && (
        <button
          type="button"
          className="ml-auto shrink-0 text-xs font-medium text-primary hover:underline"
          onClick={() => onResolve(item.code)}
        >
          Resolver
        </button>
      )}
    </li>
  );
}

/** Modal "Ligar o Agente de IA para todos": bloqueadores impedem, recomendações não. */
export function ActivationDialog({ agent, onOpenChange, onResolve }: Props) {
  const readiness = useAgentReadiness(agent?.id ?? null, !!agent);
  const setStatus = useSetAgentStatus();
  const data = readiness.data;
  const pendingBlockers = data?.blockers.filter((b) => !b.ok) ?? [];
  const hasChannel =
    !!data && !pendingBlockers.some((b) => b.code === "NO_CHANNEL" || b.code === "NO_MAIL");

  return (
    <Dialog open={!!agent} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>Ligar o Agente de IA para todos</DialogTitle>
          <DialogDescription>
            {agent && !hasChannel && data
              ? `${agent.name} não tem canal: assim, não atende ninguém.`
              : `${agent?.name ?? "O agente"} passa a responder sozinho nos números vinculados.`}
          </DialogDescription>
        </DialogHeader>

        {readiness.isLoading || !data ? (
          <Skeleton className="h-32 w-full" />
        ) : (
          <div className="space-y-4">
            <section className="space-y-2 rounded-lg border p-3">
              <h3 className="text-sm font-semibold">Antes de ligar, resolva</h3>
              <ul className="space-y-1.5">
                {data.blockers.map((b) => (
                  <Item key={b.code} item={b} onResolve={onResolve} />
                ))}
              </ul>
            </section>
            <section className="space-y-2 rounded-lg border border-dashed p-3">
              <h3 className="flex items-center gap-1.5 text-sm font-semibold">
                <Lightbulb className="h-4 w-4 text-primary" />
                Recomendado
              </h3>
              <p className="text-xs text-muted-foreground">Não impede de ligar.</p>
              <ul className="space-y-1.5">
                {data.recommendations.map((r) => (
                  <Item key={r.code} item={r} onResolve={onResolve} />
                ))}
              </ul>
            </section>
          </div>
        )}

        <DialogFooter>
          <Button variant="outline" onClick={() => onOpenChange(false)}>
            Cancelar
          </Button>
          <Button
            disabled={!data || pendingBlockers.length > 0 || setStatus.isPending}
            onClick={() =>
              agent &&
              setStatus.mutate(
                { id: agent.id, status: "LIGADO" },
                { onSuccess: () => onOpenChange(false) },
              )
            }
          >
            Ligar para todos
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
