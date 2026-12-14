"use client";

import { useState } from "react";
import { KeyRound, Pencil, Plus, Trash2 } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { PageTitle } from "@/components/common/PageTitle";
import { CopyField } from "@/features/connections/components/integrations/CopyField";
import { OutboundWebhookDialog } from "@/features/connections/components/integrations/OutboundWebhookDialog";
import {
  useDeleteOutboundWebhook,
  useOutboundWebhooks,
  useRotateWebhookSecret,
} from "@/features/connections/hooks/usePlatform";
import type { OutboundWebhook } from "@/features/connections/types/platform.types";

/** Integrações › API e Webhook: avisos que o CRM manda para outros sistemas. */
export default function ApiWebhookPage() {
  const { data = [], isLoading } = useOutboundWebhooks();
  const remove = useDeleteOutboundWebhook();
  const rotate = useRotateWebhookSecret();
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<OutboundWebhook | null>(null);
  const [toDelete, setToDelete] = useState<OutboundWebhook | null>(null);
  const [secret, setSecret] = useState<{ id: string; value: string } | null>(null);

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div className="flex items-center justify-between gap-2">
        <div className="space-y-1">
          <PageTitle>Enviar avisos</PageTitle>
          <p className="text-sm text-muted-foreground">
            O CRM chama o seu endereço quando algo acontece. Cada aviso vai assinado
            (X-Webhook-Signature) e é reenviado se falhar.
          </p>
        </div>
        <Button
          onClick={() => {
            setEditing(null);
            setDialogOpen(true);
          }}
        >
          <Plus className="mr-1 h-4 w-4" /> Novo cadastro
        </Button>
      </div>

      {!isLoading && data.length === 0 ? (
        <p className="text-sm text-muted-foreground">Nenhum aviso cadastrado.</p>
      ) : (
        <Card>
          <CardContent className="divide-y p-0">
            {data.map((w) => (
              <div key={w.id} className="space-y-2 p-3">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="flex-1 truncate font-mono text-xs">{w.url}</span>
                  {w.description && <span className="text-sm">{w.description}</span>}
                  <Badge variant="outline">{w.events.length} eventos</Badge>
                  <Badge variant="outline">
                    {w.channelIds.length === 0
                      ? "Todos os números"
                      : `${w.channelIds.length} números`}
                  </Badge>
                  <Badge variant={w.active ? "secondary" : "outline"}>
                    {w.active ? "Ativo" : "Pausado"}
                  </Badge>
                  <Button
                    size="icon"
                    variant="ghost"
                    aria-label="Gerar novo segredo"
                    disabled={rotate.isPending}
                    onClick={async () => {
                      const r = await rotate.mutateAsync(w.id);
                      if (r.secret) setSecret({ id: w.id, value: r.secret });
                    }}
                  >
                    <KeyRound className="h-4 w-4" />
                  </Button>
                  <Button
                    size="icon"
                    variant="ghost"
                    aria-label="Editar"
                    onClick={() => {
                      setEditing(w);
                      setDialogOpen(true);
                    }}
                  >
                    <Pencil className="h-4 w-4" />
                  </Button>
                  <Button
                    size="icon"
                    variant="ghost"
                    aria-label="Apagar"
                    onClick={() => setToDelete(w)}
                  >
                    <Trash2 className="h-4 w-4" />
                  </Button>
                </div>
                {secret?.id === w.id && (
                  <div className="space-y-1">
                    <p className="text-xs text-muted-foreground">
                      Segredo novo (aparece só agora; o anterior deixou de valer):
                    </p>
                    <CopyField value={secret.value} label="segredo" />
                  </div>
                )}
              </div>
            ))}
          </CardContent>
        </Card>
      )}

      <OutboundWebhookDialog
        key={dialogOpen ? (editing?.id ?? "new") : "closed"}
        open={dialogOpen}
        onOpenChange={setDialogOpen}
        webhook={editing}
      />
      <ConfirmDialog
        open={!!toDelete}
        onOpenChange={(open) => !open && setToDelete(null)}
        title="Apagar aviso"
        description={`Parar de enviar avisos para ${toDelete?.url}?`}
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
