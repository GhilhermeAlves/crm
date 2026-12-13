"use client";

import { useState } from "react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { ErrorCard } from "@/components/common/ErrorCard";
import { SkeletonTable } from "@/components/feedback/SkeletonTable";
import { useExecutionLogs } from "../../hooks/useIntegrations";
import type { ExecutionLog, LogDirection } from "../../types/integrations.types";

const DIRECTION_LABEL: Record<LogDirection, string> = {
  OUTBOUND: "Consulta enviada",
  INBOUND_PARTNER: "Dados recebidos",
};

/** Histórico: consultas a sistemas (30 dias) e dados recebidos (7 dias, sem texto de mensagem). */
export function ExecutionLogTable() {
  const [direction, setDirection] = useState<LogDirection | undefined>();
  const [page, setPage] = useState(0);
  const [open, setOpen] = useState<ExecutionLog | null>(null);
  const { data, isLoading, error, refetch } = useExecutionLogs(direction, page);

  return (
    <div className="space-y-3">
      <div className="flex flex-wrap items-center gap-2">
        {([undefined, "OUTBOUND", "INBOUND_PARTNER"] as const).map((d) => (
          <Button
            key={d ?? "ALL"}
            size="sm"
            variant={direction === d ? "default" : "outline"}
            onClick={() => {
              setDirection(d);
              setPage(0);
            }}
          >
            {d ? DIRECTION_LABEL[d] : "Tudo"}
          </Button>
        ))}
        <span className="text-xs text-muted-foreground">
          Consultas ficam 30 dias; dados recebidos, 7 dias.
        </span>
      </div>
      {isLoading ? (
        <SkeletonTable rows={5} columns={4} />
      ) : error ? (
        <ErrorCard message={(error as Error).message} onRetry={() => refetch()} />
      ) : !data || data.length === 0 ? (
        <p className="py-6 text-center text-sm text-muted-foreground">Nada no histórico ainda.</p>
      ) : (
        <div className="overflow-x-auto rounded-md border">
          <table className="w-full text-sm">
            <thead className="bg-muted/50 text-left text-xs text-muted-foreground">
              <tr>
                <th className="p-2">Quando</th>
                <th className="p-2">Tipo</th>
                <th className="p-2">Integração</th>
                <th className="p-2">Resultado</th>
                <th className="p-2" />
              </tr>
            </thead>
            <tbody>
              {data.map((log) => (
                <tr key={log.id} className="border-t align-top">
                  <td className="whitespace-nowrap p-2">
                    {new Date(log.createdAt).toLocaleString("pt-BR")}
                  </td>
                  <td className="p-2">{DIRECTION_LABEL[log.direction]}</td>
                  <td className="p-2">
                    <p className="font-medium">{log.sourceName ?? "—"}</p>
                    <p className="max-w-xs truncate text-xs text-muted-foreground">{log.target}</p>
                  </td>
                  <td className="p-2">
                    <Badge variant={log.success ? "secondary" : "destructive"}>
                      {log.success ? "OK" : "Falhou"}
                      {log.httpStatus ? ` · ${log.httpStatus}` : ""}
                      {log.durationMs != null ? ` · ${log.durationMs} ms` : ""}
                    </Badge>
                    {log.error && <p className="mt-1 text-xs text-destructive">{log.error}</p>}
                  </td>
                  <td className="p-2 text-right">
                    {log.payload != null && (
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={() => setOpen(open?.id === log.id ? null : log)}
                      >
                        {open?.id === log.id ? "Fechar" : "Detalhes"}
                      </Button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {open && (
        <pre className="max-h-72 overflow-auto rounded-md bg-muted p-3 text-xs">
          {JSON.stringify(open.payload, null, 2)}
        </pre>
      )}
      <div className="flex justify-end gap-2">
        <Button size="sm" variant="outline" disabled={page === 0} onClick={() => setPage(page - 1)}>
          Anterior
        </Button>
        <Button
          size="sm"
          variant="outline"
          disabled={!data || data.length < 50}
          onClick={() => setPage(page + 1)}
        >
          Próxima
        </Button>
      </div>
    </div>
  );
}
