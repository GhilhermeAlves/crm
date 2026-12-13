"use client";

import { useState } from "react";
import { Eye, RotateCcw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { useAgentVersions, useRestoreVersion } from "../../hooks/useAgents";
import type { AgentProfile } from "../../types/agents.types";

const fmt = (iso: string | null) => (iso ? new Date(iso).toLocaleString("pt-BR") : "—");

/** Aba Histórico: uma versão por salvamento, com visualizar e restaurar. */
export function HistoryTab({ agent, dirty }: { agent: AgentProfile; dirty: boolean }) {
  const { data = [], isLoading } = useAgentVersions(agent.id);
  const restore = useRestoreVersion();
  const [viewing, setViewing] = useState<string | null>(null);

  if (isLoading) return <Skeleton className="h-32 w-full" />;
  if (data.length === 0) {
    return (
      <p className="rounded-lg border border-dashed p-6 text-center text-sm text-muted-foreground">
        Nenhuma versão ainda. Cada vez que você salvar, uma versão fica guardada aqui.
      </p>
    );
  }

  return (
    <ul className="space-y-2">
      {data.map((v, index) => (
        <li key={v.id} className="rounded-lg border p-3">
          <div className="flex items-center gap-2">
            <div className="flex-1">
              <p className="text-sm font-medium">
                Versão {v.versionNumber}
                {index === 0 && <span className="ml-2 text-xs text-muted-foreground">(atual)</span>}
              </p>
              <p className="text-xs text-muted-foreground">{fmt(v.createdAt)}</p>
            </div>
            <Button
              type="button"
              variant="ghost"
              size="sm"
              onClick={() => setViewing(viewing === v.id ? null : v.id)}
            >
              <Eye className="mr-1 h-4 w-4" />
              Ver
            </Button>
            {index > 0 && (
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={restore.isPending}
                title={dirty ? "Alterações não salvas serão descartadas" : undefined}
                onClick={() => restore.mutate({ id: agent.id, versionId: v.id })}
              >
                <RotateCcw className="mr-1 h-4 w-4" />
                Restaurar
              </Button>
            )}
          </div>
          {viewing === v.id && (
            <pre className="mt-2 max-h-80 overflow-auto rounded bg-muted p-2 text-xs">
              {JSON.stringify(v.snapshot, null, 2)}
            </pre>
          )}
        </li>
      ))}
    </ul>
  );
}
