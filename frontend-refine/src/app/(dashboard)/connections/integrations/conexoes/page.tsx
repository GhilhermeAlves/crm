"use client";

import { useState } from "react";
import { Loader2, Pencil, Play, Plus, Trash2 } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { PageTitle } from "@/components/common/PageTitle";
import { ConnectionDialog } from "@/features/connections/components/integrations/ConnectionDialog";
import { useConnections, useDeleteConnection } from "@/features/connections/hooks/useIntegrations";
import { IntegrationsService } from "@/features/connections/services/integrations.service";
import type {
  ExternalConnection,
  RunResult,
} from "@/features/connections/types/integrations.types";

/** Integrações › Conexões: sistemas externos consultados por fluxos e na conversa. */
export default function ConnectionsHttpPage() {
  const { data = [], isLoading } = useConnections();
  const remove = useDeleteConnection();
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<ExternalConnection | null>(null);
  const [toDelete, setToDelete] = useState<ExternalConnection | null>(null);
  const [testing, setTesting] = useState<string | null>(null);
  const [result, setResult] = useState<{ id: string; result: RunResult } | null>(null);

  const test = async (c: ExternalConnection) => {
    setTesting(c.id);
    try {
      setResult({ id: c.id, result: await IntegrationsService.testConnection(c.id) });
    } finally {
      setTesting(null);
    }
  };

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div className="flex items-center justify-between gap-2">
        <div className="space-y-1">
          <PageTitle>Conexões</PageTitle>
          <p className="text-sm text-muted-foreground">
            Endereços de outros sistemas usados no passo &quot;Consultar sistema&quot; dos fluxos e
            dentro da conversa.
          </p>
        </div>
        <Button
          onClick={() => {
            setEditing(null);
            setDialogOpen(true);
          }}
        >
          <Plus className="mr-1 h-4 w-4" /> Nova conexão
        </Button>
      </div>

      {!isLoading && data.length === 0 ? (
        <p className="text-sm text-muted-foreground">Nenhuma conexão criada.</p>
      ) : (
        <Card>
          <CardContent className="divide-y p-0">
            {data.map((c) => (
              <div key={c.id} className="space-y-2 p-3">
                <div className="flex flex-wrap items-center gap-2">
                  <Badge variant="outline">{c.method}</Badge>
                  <span className="font-medium">{c.name}</span>
                  <span className="flex-1 truncate font-mono text-xs text-muted-foreground">
                    {c.url}
                  </span>
                  {c.showInConversation && <Badge variant="secondary">Na conversa</Badge>}
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={testing === c.id}
                    onClick={() => test(c)}
                  >
                    {testing === c.id ? (
                      <Loader2 className="mr-1 h-4 w-4 animate-spin" />
                    ) : (
                      <Play className="mr-1 h-4 w-4" />
                    )}
                    Testar
                  </Button>
                  <Button
                    size="icon"
                    variant="ghost"
                    aria-label={`Editar ${c.name}`}
                    onClick={() => {
                      setEditing(c);
                      setDialogOpen(true);
                    }}
                  >
                    <Pencil className="h-4 w-4" />
                  </Button>
                  <Button
                    size="icon"
                    variant="ghost"
                    aria-label={`Apagar ${c.name}`}
                    onClick={() => setToDelete(c)}
                  >
                    <Trash2 className="h-4 w-4" />
                  </Button>
                </div>
                {result?.id === c.id && (
                  <div className="space-y-1">
                    <p className={result.result.success ? "text-sm" : "text-sm text-destructive"}>
                      {result.result.success ? "Respondeu" : "Falhou"}
                      {result.result.httpStatus ? ` · HTTP ${result.result.httpStatus}` : ""}
                      {` · ${result.result.durationMs} ms`}
                      {result.result.error ? ` · ${result.result.error}` : ""}
                    </p>
                    {result.result.body != null && (
                      <pre className="max-h-56 overflow-auto rounded-md bg-muted p-2 text-xs">
                        {JSON.stringify(result.result.body, null, 2)}
                      </pre>
                    )}
                  </div>
                )}
              </div>
            ))}
          </CardContent>
        </Card>
      )}

      <ConnectionDialog
        key={dialogOpen ? (editing?.id ?? "new") : "closed"}
        open={dialogOpen}
        onOpenChange={setDialogOpen}
        connection={editing}
      />
      <ConfirmDialog
        open={!!toDelete}
        onOpenChange={(open) => !open && setToDelete(null)}
        title="Apagar conexão"
        description={`Apagar "${toDelete?.name}"? Fluxos que usam esta conexão vão falhar no passo.`}
        confirmLabel="Apagar"
        variant="destructive"
        onConfirm={() => {
          if (toDelete) remove.mutate(toDelete.id);
          setToDelete(null);
        }}
      />
    </div>
  );
}
