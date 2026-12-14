"use client";

import Link from "next/link";
import { useState } from "react";
import { Plus, Trash2 } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { PageTitle } from "@/components/common/PageTitle";
import { ROUTES } from "@/lib/constants";
import { useDeleteInbound, useInboundWebhooks } from "@/features/connections/hooks/useIntegrations";
import type { InboundWebhook } from "@/features/connections/types/integrations.types";

/** Integrações › Receber dados: links que outros sistemas chamam. */
export default function InboundWebhooksPage() {
  const { data = [], isLoading } = useInboundWebhooks();
  const remove = useDeleteInbound();
  const [toDelete, setToDelete] = useState<InboundWebhook | null>(null);

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div className="flex items-center justify-between gap-2">
        <div className="space-y-1">
          <PageTitle>Receber dados</PageTitle>
          <p className="text-sm text-muted-foreground">
            Outro sistema envia JSON para o link e o CRM dispara um fluxo na conversa.
          </p>
        </div>
        <Button asChild>
          <Link href={`${ROUTES.INTEGRATIONS_INBOUND}/novo`}>
            <Plus className="mr-1 h-4 w-4" /> Novo link
          </Link>
        </Button>
      </div>
      {!isLoading && data.length === 0 ? (
        <p className="text-sm text-muted-foreground">Nenhum link criado.</p>
      ) : (
        <Card>
          <CardContent className="divide-y p-0">
            {data.map((w) => (
              <div key={w.id} className="flex items-center gap-3 p-3">
                <Link
                  href={`${ROUTES.INTEGRATIONS_INBOUND}/${w.id}`}
                  className="flex-1 font-medium hover:underline"
                >
                  {w.name}
                </Link>
                <span className="font-mono text-xs text-muted-foreground">{w.tokenPrefix}…</span>
                <Badge variant={w.status === "ACTIVE" ? "secondary" : "outline"}>
                  {w.status === "ACTIVE" ? "Ativo" : "Pausado"}
                </Badge>
                <Button
                  variant="ghost"
                  size="icon"
                  aria-label={`Apagar ${w.name}`}
                  onClick={() => setToDelete(w)}
                >
                  <Trash2 className="h-4 w-4" />
                </Button>
              </div>
            ))}
          </CardContent>
        </Card>
      )}
      <ConfirmDialog
        open={!!toDelete}
        onOpenChange={(open) => !open && setToDelete(null)}
        title="Apagar link"
        description={`Apagar "${toDelete?.name}"? O outro sistema não conseguirá mais enviar dados.`}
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
