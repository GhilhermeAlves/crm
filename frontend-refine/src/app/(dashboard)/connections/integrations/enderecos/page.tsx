"use client";

import Link from "next/link";
import { RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { PageTitle } from "@/components/common/PageTitle";
import { ROUTES } from "@/lib/constants";
import { useInboundWebhooks, useRotateInbound } from "@/features/connections/hooks/useIntegrations";

/**
 * Integrações › Endereços: os links públicos. O token só é guardado como hash, então
 * aqui aparece o começo de cada um; para ver o endereço inteiro, gere um novo.
 */
export default function AddressesPage() {
  const { data = [] } = useInboundWebhooks();
  const rotate = useRotateInbound();
  const base = typeof window === "undefined" ? "" : window.location.origin;

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div className="space-y-1">
        <PageTitle>Endereços</PageTitle>
        <p className="text-sm text-muted-foreground">
          Os links de receber dados. Por segurança, o endereço completo aparece só ao criar ou gerar
          de novo.
        </p>
      </div>
      {data.length === 0 ? (
        <p className="text-sm text-muted-foreground">Nenhum link criado.</p>
      ) : (
        <Card>
          <CardContent className="divide-y p-0">
            {data.map((w) => (
              <div key={w.id} className="flex flex-wrap items-center gap-3 p-3">
                <Link
                  href={`${ROUTES.INTEGRATIONS_INBOUND}/${w.id}`}
                  className="min-w-40 font-medium hover:underline"
                >
                  {w.name}
                </Link>
                <span className="flex-1 truncate font-mono text-xs text-muted-foreground">
                  POST {base}/api/v1/public/flow-webhooks/{w.tokenPrefix}…
                </span>
                <Button
                  size="sm"
                  variant="outline"
                  disabled={rotate.isPending}
                  onClick={async () => {
                    const r = await rotate.mutateAsync(w.id);
                    if (r.token) sessionStorage.setItem(`inbound-token:${w.id}`, r.token);
                    window.location.assign(`${ROUTES.INTEGRATIONS_INBOUND}/${w.id}`);
                  }}
                >
                  <RefreshCw className="mr-1 h-4 w-4" /> Gerar novo
                </Button>
              </div>
            ))}
          </CardContent>
        </Card>
      )}
    </div>
  );
}
