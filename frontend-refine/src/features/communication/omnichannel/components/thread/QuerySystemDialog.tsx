"use client";

import { useState } from "react";
import { Loader2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { useConnections, apiError } from "@/features/connections/hooks/useIntegrations";
import { IntegrationsService } from "@/features/connections/services/integrations.service";
import type { RunResult } from "@/features/connections/types/integrations.types";

/** "Consultar sistema": roda uma conexão de Integrações com os dados desta conversa. */
export function QuerySystemDialog({
  conversationId,
  open,
  onOpenChange,
}: {
  conversationId: string;
  open: boolean;
  onOpenChange: (open: boolean) => void;
}) {
  const { data = [], isLoading } = useConnections(open);
  const available = data.filter((c) => c.showInConversation);
  const [running, setRunning] = useState<string | null>(null);
  const [result, setResult] = useState<RunResult | null>(null);
  const [error, setError] = useState<string | null>(null);

  const run = async (id: string) => {
    setRunning(id);
    setResult(null);
    setError(null);
    try {
      setResult(await IntegrationsService.runInConversation(id, conversationId));
    } catch (e) {
      setError(apiError(e, "Não foi possível consultar."));
    } finally {
      setRunning(null);
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-[560px]">
        <DialogHeader>
          <DialogTitle>Consultar sistema</DialogTitle>
        </DialogHeader>
        {isLoading ? (
          <p className="text-sm text-muted-foreground">Carregando…</p>
        ) : available.length === 0 ? (
          <p className="text-sm text-muted-foreground">
            Nenhuma consulta liberada para as conversas. Crie em Conexões › Integrações › Conexões e
            marque &quot;Mostrar na conversa&quot;.
          </p>
        ) : (
          <div className="space-y-3">
            <div className="flex flex-wrap gap-2">
              {available.map((c) => (
                <Button
                  key={c.id}
                  variant="outline"
                  size="sm"
                  disabled={!!running}
                  onClick={() => void run(c.id)}
                >
                  {running === c.id && <Loader2 className="mr-1 h-4 w-4 animate-spin" />}
                  {c.name}
                </Button>
              ))}
            </div>
            {error && <p className="text-sm text-destructive">{error}</p>}
            {result && (
              <div className="space-y-1">
                <p className={result.success ? "text-sm" : "text-sm text-destructive"}>
                  {result.success ? "Resposta" : (result.error ?? "Falhou")}
                </p>
                {result.body != null && (
                  <pre className="max-h-72 overflow-auto rounded-md bg-muted p-2 text-xs">
                    {JSON.stringify(result.body, null, 2)}
                  </pre>
                )}
              </div>
            )}
          </div>
        )}
      </DialogContent>
    </Dialog>
  );
}
