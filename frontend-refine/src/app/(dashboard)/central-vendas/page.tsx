"use client";

import { useState } from "react";
import { ErrorCard } from "@/components/common/ErrorCard";
import { PageTitle } from "@/components/common/PageTitle";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { usePipelines } from "@/features/sales/pipeline/hooks/usePipelines";
import { SalesCenter } from "@/features/sales/playbook/components/SalesCenter";
import { usePlaybook } from "@/features/sales/playbook/hooks/usePlaybook";

/** Central de vendas: o roteiro que o vendedor e o assistente seguem em cada pipeline. */
export default function SalesCenterPage() {
  const { user } = useAuth();
  const companyId = user?.companyId ?? null;
  const { can } = useAuthorization();
  const allowed = can("pipeline:page:view");
  const canEdit = can("pipeline:update");
  const pipelines = usePipelines(allowed ? companyId : null);
  const [wanted, setWanted] = useState<string | null>(null);
  const active = (pipelines.data ?? []).filter((p) => p.active);
  const pipeline = active.find((p) => p.id === wanted) ?? active[0] ?? null;
  const playbook = usePlaybook(companyId, pipeline?.id ?? null);

  if (!allowed) {
    return (
      <p className="py-12 text-center text-muted-foreground">
        Você não tem acesso à Central de vendas.
      </p>
    );
  }
  const failed = pipelines.isError ? pipelines : playbook.isError ? playbook : null;
  const stages = [...(pipeline?.stages ?? [])]
    .sort((a, b) => a.order - b.order)
    .map((s) => ({ id: s.id, name: s.name }));

  return (
    <div className="mx-auto w-full max-w-7xl space-y-5 pb-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <PageTitle>Central de vendas</PageTitle>
          <p className="text-sm text-muted-foreground">
            {pipeline
              ? `O pipeline ${pipeline.name} tem ${stages.length} ${stages.length === 1 ? "etapa" : "etapas"}. Escreva o que o vendedor faz em cada uma.`
              : "Escreva o roteiro que o vendedor segue em cada etapa."}
          </p>
        </div>
        {active.length > 1 && (
          <select
            aria-label="Pipeline"
            className="h-9 rounded-md border bg-background px-3 text-sm"
            value={pipeline?.id ?? ""}
            onChange={(e) => setWanted(e.target.value)}
          >
            {active.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name}
              </option>
            ))}
          </select>
        )}
      </div>
      {failed ? (
        <ErrorCard message={failed.error?.message ?? ""} onRetry={() => failed.refetch()} />
      ) : pipelines.data && !pipeline ? (
        <p className="py-12 text-center text-muted-foreground">
          Crie um pipeline para escrever o roteiro de vendas.
        </p>
      ) : !playbook.data || !pipeline ? (
        <Skeleton className="h-96 w-full" />
      ) : (
        <SalesCenter
          key={pipeline.id}
          companyId={companyId}
          pipelineId={pipeline.id}
          stages={stages}
          playbook={playbook.data}
          canEdit={canEdit}
        />
      )}
    </div>
  );
}
