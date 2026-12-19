"use client";

import { useState } from "react";
import { Loader2, Play, Plus, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import {
  useAddToSuite,
  useAgentSuite,
  useRemoveFromSuite,
  useRunSuite,
  useSuiteCandidates,
} from "../../hooks/useAgents";
import type { AgentProfile, SuiteRunResult } from "../../types/agents.types";
import { KnowledgeSources } from "./KnowledgeSources";

function PickDialog({
  agent,
  open,
  onOpenChange,
  already,
}: {
  agent: AgentProfile;
  open: boolean;
  onOpenChange: (v: boolean) => void;
  already: string[];
}) {
  const { data = [], isLoading } = useSuiteCandidates(open);
  const add = useAddToSuite();
  const [picked, setPicked] = useState<string[]>([]);
  const list = data.filter((c) => !already.includes(c.conversationId));

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>Escolher conversas</DialogTitle>
          <DialogDescription>Conversas reais atendidas por agentes de IA.</DialogDescription>
        </DialogHeader>
        <div className="max-h-80 space-y-1 overflow-auto">
          {isLoading && <Loader2 className="mx-auto h-5 w-5 animate-spin" />}
          {!isLoading && list.length === 0 && (
            <p className="py-4 text-center text-sm text-muted-foreground">
              Nenhuma conversa disponível.
            </p>
          )}
          {list.map((c) => (
            <label
              key={c.conversationId}
              className="flex cursor-pointer items-center gap-2 rounded p-2 text-sm hover:bg-muted"
            >
              <Checkbox
                checked={picked.includes(c.conversationId)}
                onCheckedChange={(v) =>
                  setPicked(
                    v
                      ? [...picked, c.conversationId]
                      : picked.filter((x) => x !== c.conversationId),
                  )
                }
              />
              <span className="flex-1">{c.contactName ?? c.phone ?? c.conversationId}</span>
            </label>
          ))}
        </div>
        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            Cancelar
          </Button>
          <Button
            type="button"
            disabled={picked.length === 0 || add.isPending}
            onClick={() =>
              add.mutate(
                { id: agent.id, conversationIds: picked },
                {
                  onSuccess: () => {
                    setPicked([]);
                    onOpenChange(false);
                  },
                },
              )
            }
          >
            Adicionar ({picked.length})
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

/** Aba Conjunto de teste: reprocessa conversas salvas com a configuração atual, sem enviar nada. */
export function TestSuiteTab({ agent }: { agent: AgentProfile }) {
  const suite = useAgentSuite(agent.id);
  const remove = useRemoveFromSuite();
  const run = useRunSuite();
  const [picking, setPicking] = useState(false);
  const [result, setResult] = useState<SuiteRunResult | null>(null);
  const items = suite.data ?? [];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="text-sm text-muted-foreground">
          Roda as mensagens dos clientes de novo com a configuração salva. Nada é enviado e nenhuma
          conversa é alterada.
        </p>
        <div className="flex gap-2">
          <Button type="button" variant="outline" onClick={() => setPicking(true)}>
            <Plus className="mr-2 h-4 w-4" />
            Escolher conversas
          </Button>
          <Button
            type="button"
            disabled={items.length === 0 || run.isPending}
            onClick={() => run.mutate(agent.id, { onSuccess: setResult })}
          >
            {run.isPending ? (
              <Loader2 className="mr-2 h-4 w-4 animate-spin" />
            ) : (
              <Play className="mr-2 h-4 w-4" />
            )}
            Rodar conjunto de teste
          </Button>
        </div>
      </div>

      <ul className="divide-y rounded-lg border">
        {items.length === 0 && (
          <li className="p-4 text-center text-sm text-muted-foreground">
            Nenhuma conversa no conjunto.
          </li>
        )}
        {items.map((c) => (
          <li key={c.conversationId} className="flex items-center gap-2 p-3 text-sm">
            <span className="flex-1">{c.contactName ?? c.phone ?? c.conversationId}</span>
            <Button
              type="button"
              variant="ghost"
              size="icon"
              aria-label="Tirar do conjunto"
              onClick={() => remove.mutate({ id: agent.id, conversationId: c.conversationId })}
            >
              <Trash2 className="h-4 w-4" />
            </Button>
          </li>
        ))}
      </ul>

      {result &&
        result.conversations.map((conv) => (
          <div key={conv.conversationId} className="space-y-2 rounded-lg border p-3">
            <p className="text-xs text-muted-foreground">
              Conversa{" "}
              {items.find((i) => i.conversationId === conv.conversationId)?.contactName ??
                conv.conversationId}
            </p>
            {conv.error && <p className="text-sm text-destructive">{conv.error}</p>}
            {conv.messages.map((m, i) => (
              <div key={i} className="grid gap-2 text-sm md:grid-cols-3">
                <p className="rounded bg-muted p-2">
                  <span className="block text-xs font-medium">Cliente</span>
                  {m.customerText}
                </p>
                <p className="rounded border p-2">
                  <span className="block text-xs font-medium">Antes</span>
                  {m.previousReply ?? "—"}
                </p>
                <div className="space-y-2 rounded border border-primary p-2">
                  <p>
                    <span className="block text-xs font-medium">Agora</span>
                    {m.newReply}
                  </p>
                  <KnowledgeSources sources={m.sources} />
                </div>
              </div>
            ))}
          </div>
        ))}

      <PickDialog
        agent={agent}
        open={picking}
        onOpenChange={setPicking}
        already={items.map((i) => i.conversationId)}
      />
    </div>
  );
}
