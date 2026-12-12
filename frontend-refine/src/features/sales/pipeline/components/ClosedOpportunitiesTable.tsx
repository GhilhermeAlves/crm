"use client";

import { Badge } from "@/components/ui/badge";
import { DataTable, type ColumnDef } from "@/components/ui/data-table";
import { SkeletonTable } from "@/components/feedback/SkeletonTable";
import { ErrorCard } from "@/components/common/ErrorCard";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { useOpportunities, useReopenOpportunity } from "../hooks/useOpportunities";
import type { Opportunity } from "../types/pipeline.types";

const currency = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });

function closedAt(o: Opportunity): string | null {
  return o.status === "WON" ? o.wonAt : o.lostAt;
}

function formatDate(value: string | null): string {
  if (!value) return "—";
  const d = new Date(value);
  return Number.isNaN(d.getTime()) ? "—" : d.toLocaleDateString("pt-BR");
}

const columns: ColumnDef<Opportunity>[] = [
  {
    id: "title",
    header: "Oportunidade",
    hideable: false,
    className: "font-medium",
    sortValue: (o) => o.title,
    cell: (o) => o.title,
  },
  {
    id: "result",
    header: "Resultado",
    sortValue: (o) => o.status,
    cell: (o) =>
      o.status === "WON" ? (
        <Badge className="bg-emerald-600 hover:bg-emerald-600">Ganha</Badge>
      ) : (
        <Badge variant="destructive">Perdida</Badge>
      ),
  },
  {
    id: "value",
    header: "Valor",
    sortValue: (o) => o.value,
    cell: (o) => (o.value == null ? "Sem dados" : currency.format(o.value)),
  },
  {
    id: "stage",
    header: "Etapa",
    className: "text-sm text-muted-foreground",
    sortValue: (o) => o.stageName,
    cell: (o) => o.stageName ?? "—",
  },
  {
    id: "lossReason",
    header: "Motivo",
    className: "text-sm text-muted-foreground",
    cell: (o) => o.lossReason ?? "—",
  },
  {
    id: "closedAt",
    header: "Concluída em",
    className: "text-sm text-muted-foreground",
    sortValue: (o) => closedAt(o),
    cell: (o) => formatDate(closedAt(o)),
  },
];

export function ClosedOpportunitiesTable({
  opportunities,
  onReopen,
  onOpen,
}: {
  opportunities: Opportunity[];
  onReopen?: (id: string) => void;
  onOpen?: (id: string) => void;
}) {
  return (
    <DataTable
      tableId="opportunities-closed"
      data={opportunities}
      columns={
        onReopen || onOpen
          ? [
              ...columns,
              {
                id: "actions",
                header: "",
                cell: (o) => (
                  <div className="flex justify-end gap-1">
                    {onOpen && (
                      <Button variant="ghost" size="sm" onClick={() => onOpen(o.id)}>
                        {t("funnel.card.open")}
                      </Button>
                    )}
                    {onReopen && (
                      <Button variant="ghost" size="sm" onClick={() => onReopen(o.id)}>
                        {t("funnel.reopen.action")}
                      </Button>
                    )}
                  </div>
                ),
              },
            ]
          : columns
      }
      keyExtractor={(o) => o.id}
      rowClassName={(o) =>
        o.status === "LOST"
          ? "border-l-4 border-l-red-600 bg-red-600/15 hover:bg-red-600/20"
          : "border-l-4 border-l-emerald-600"
      }
      emptyState={{ title: "Nenhuma oportunidade concluída ainda." }}
    />
  );
}

/** Todas as concluídas do funil, inclusive as que já saíram do quadro. */
export function ClosedOpportunities({
  companyId,
  pipelineId,
  canReopen,
  onOpen,
}: {
  companyId: string | null;
  pipelineId: string;
  canReopen: boolean;
  onOpen: (id: string) => void;
}) {
  const reopen = useReopenOpportunity(companyId);
  const { data, isLoading, error, refetch } = useOpportunities(companyId, pipelineId);
  if (isLoading) return <SkeletonTable rows={6} columns={4} />;
  if (error) return <ErrorCard message={error.message} onRetry={() => refetch()} />;
  return (
    <ClosedOpportunitiesTable
      opportunities={(data ?? []).filter((o) => o.status !== "OPEN")}
      onReopen={canReopen ? (id) => reopen.mutate(id) : undefined}
      onOpen={onOpen}
    />
  );
}
