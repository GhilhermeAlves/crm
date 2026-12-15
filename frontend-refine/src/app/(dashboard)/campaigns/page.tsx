"use client";

import { ListPagination } from "@/components/common/ListPagination";
import { DEFAULT_PAGE_SIZE } from "@/types/page";
import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import {
  useCampaigns,
  useCampaignMetrics,
  useDeleteCampaign,
  usePauseCampaign,
  useResumeCampaign,
  useCancelCampaign,
  useExecuteCampaign,
} from "@/features/automation/campaigns/hooks/useCampaigns";
import { CampaignTable } from "@/features/automation/campaigns/components/CampaignTable";
import {
  DeleteCampaignDialog,
  CancelCampaignDialog,
} from "@/features/automation/campaigns/components/CampaignDialogs";
import { PageTitle } from "@/components/common/PageTitle";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from "@/components/ui/tooltip";
import { Plus, RefreshCcw, Search, SlidersHorizontal, HelpCircle, Megaphone } from "lucide-react";
import type {
  AudienceType,
  Campaign,
  CampaignStatus,
} from "@/features/automation/campaigns/types/campaign.types";
import { ROUTES } from "@/lib/constants";

function formatCurrency(cents: number) {
  return (cents / 100).toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
}

export default function CampaignsPage() {
  const router = useRouter();
  const { user } = useAuth();
  const { can } = useAuthorization();
  const companyId = user?.companyId ?? null;

  const [status, setStatus] = useState("all");
  const [audienceType, setAudienceType] = useState("all");
  const [search, setSearch] = useState("");
  const [debouncedSearch, setDebouncedSearch] = useState("");
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(DEFAULT_PAGE_SIZE);
  const [deleteTarget, setDeleteTarget] = useState<Campaign | null>(null);
  const [cancelTarget, setCancelTarget] = useState<Campaign | null>(null);

  useEffect(() => {
    const t = setTimeout(() => setDebouncedSearch(search), 300);
    return () => clearTimeout(t);
  }, [search]);

  const { data, isLoading, refetch } = useCampaigns(companyId, {
    page,
    pageSize,
    status: status !== "all" ? (status as CampaignStatus) : undefined,
    audienceType: audienceType !== "all" ? (audienceType as AudienceType) : undefined,
    name: debouncedSearch || undefined,
  });
  const { data: metrics } = useCampaignMetrics(companyId);

  const deleteMutation = useDeleteCampaign(companyId);
  const pauseMutation = usePauseCampaign(companyId);
  const resumeMutation = useResumeCampaign(companyId);
  const cancelMutation = useCancelCampaign(companyId);
  const executeMutation = useExecuteCampaign(companyId);

  const canCreate = can("campaign:create");
  const canExecute = can("campaign:execute");
  const canDelete = can("campaign:delete");
  const canEdit = can("campaign:update");
  const campaigns = data?.content || [];
  const total = data?.totalElements ?? 0;

  return (
    <div className="space-y-6">
      <div className="flex items-start justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <PageTitle>Campanhas</PageTitle>
            <TooltipProvider>
              <Tooltip>
                <TooltipTrigger asChild>
                  <button
                    type="button"
                    className="text-muted-foreground hover:text-foreground"
                    aria-label="Ajuda sobre campanhas"
                  >
                    <HelpCircle className="h-4 w-4" />
                  </button>
                </TooltipTrigger>
                <TooltipContent>
                  Dispare mensagens em massa para contatos e leads da sua base.
                </TooltipContent>
              </Tooltip>
            </TooltipProvider>
          </div>
          <p className="mt-1 text-sm text-muted-foreground">Disparos em massa para a sua base</p>
        </div>
        {canCreate && (
          <Button onClick={() => router.push(ROUTES.CAMPAIGNS_NEW)}>
            <Plus className="mr-2 h-4 w-4" />
            Nova campanha
          </Button>
        )}
      </div>

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {[
          { label: "Campanhas", value: String(metrics?.campaigns ?? 0) },
          { label: "Enviadas", value: String(metrics?.sentMessages ?? 0) },
          {
            label: "Taxa de entrega",
            value:
              metrics?.deliveryRatePercent == null
                ? "Sem dados"
                : `${metrics.deliveryRatePercent.toFixed(1)}%`,
          },
          { label: "Custo total", value: formatCurrency(metrics?.totalCostCents ?? 0) },
        ].map((kpi) => (
          <Card key={kpi.label}>
            <CardContent className="p-4">
              <p className="text-sm text-muted-foreground">{kpi.label}</p>
              <p className="mt-2 text-2xl font-semibold">{kpi.value}</p>
            </CardContent>
          </Card>
        ))}
      </div>

      <div className="flex flex-wrap items-center gap-3">
        <div className="relative w-full max-w-sm">
          <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground" />
          <Input
            placeholder="Buscar campanha por nome"
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
            className="pl-9"
            aria-label="Buscar campanha por nome"
          />
        </div>
        <Popover>
          <PopoverTrigger asChild>
            <Button variant="outline">
              <SlidersHorizontal className="mr-2 h-4 w-4" />
              Filtrar
            </Button>
          </PopoverTrigger>
          <PopoverContent className="w-72 space-y-3" align="start">
            <div className="space-y-1">
              <p className="text-sm font-medium">Status</p>
              <Select
                value={status}
                onValueChange={(v) => {
                  setStatus(v);
                  setPage(0);
                }}
              >
                <SelectTrigger aria-label="Filtrar por status">
                  <SelectValue placeholder="Status" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="all">Todos os status</SelectItem>
                  <SelectItem value="DRAFT">Rascunho</SelectItem>
                  <SelectItem value="SCHEDULED">Agendada</SelectItem>
                  <SelectItem value="RUNNING">Em execução</SelectItem>
                  <SelectItem value="PAUSED">Pausada</SelectItem>
                  <SelectItem value="COMPLETED">Concluída</SelectItem>
                  <SelectItem value="CANCELLED">Cancelada</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <p className="text-sm font-medium">Público</p>
              <Select
                value={audienceType}
                onValueChange={(v) => {
                  setAudienceType(v);
                  setPage(0);
                }}
              >
                <SelectTrigger aria-label="Filtrar por público">
                  <SelectValue placeholder="Público" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="all">Todo público</SelectItem>
                  <SelectItem value="CONTACTS">Contatos</SelectItem>
                  <SelectItem value="LEADS">Leads</SelectItem>
                </SelectContent>
              </Select>
            </div>
          </PopoverContent>
        </Popover>
        <Button variant="outline" size="icon" onClick={() => refetch()} aria-label="Atualizar">
          <RefreshCcw className="h-4 w-4" />
        </Button>
        <div className="ml-auto text-sm text-muted-foreground">
          {campaigns.length} de {total}
        </div>
      </div>

      {!isLoading && campaigns.length === 0 ? (
        <Card>
          <CardContent className="flex flex-col items-center justify-center gap-3 py-14 text-center">
            <div className="rounded-full bg-muted p-3">
              <Megaphone className="h-6 w-6 text-muted-foreground" />
            </div>
            <div>
              <p className="font-medium">Nenhuma campanha ainda</p>
              <p className="text-sm text-muted-foreground">
                Crie uma campanha para disparar mensagens à sua base.
              </p>
            </div>
            {canCreate && (
              <Button onClick={() => router.push(ROUTES.CAMPAIGNS_NEW)}>
                <Plus className="mr-2 h-4 w-4" />
                Nova campanha
              </Button>
            )}
          </CardContent>
        </Card>
      ) : (
        <CampaignTable
          campaigns={campaigns}
          isLoading={isLoading}
          canEdit={canEdit}
          onDelete={canDelete ? setDeleteTarget : undefined}
          onPause={canExecute ? (c) => pauseMutation.mutate(c.id) : undefined}
          onResume={canExecute ? (c) => resumeMutation.mutate(c.id) : undefined}
          onCancel={canExecute ? setCancelTarget : undefined}
          onExecute={
            canExecute
              ? (c) => {
                  if (
                    window.confirm(
                      `Executar a campanha "${c.name}" agora para ${c.estimatedRecipients} destinatários?`,
                    )
                  ) {
                    executeMutation.mutate(c.id);
                  }
                }
              : undefined
          }
        />
      )}

      {data && data.totalElements > 0 && (
        <ListPagination
          page={page}
          pageSize={pageSize}
          totalPages={data.totalPages}
          totalElements={data.totalElements}
          onPageChange={setPage}
          onPageSizeChange={(size) => {
            setPageSize(size);
            setPage(0);
          }}
        />
      )}

      <DeleteCampaignDialog
        campaign={deleteTarget}
        open={!!deleteTarget}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
        onConfirm={() => {
          if (deleteTarget) {
            deleteMutation.mutate(deleteTarget.id, { onSuccess: () => setDeleteTarget(null) });
          }
        }}
        isLoading={deleteMutation.isPending}
      />
      <CancelCampaignDialog
        campaign={cancelTarget}
        open={!!cancelTarget}
        onOpenChange={(open) => !open && setCancelTarget(null)}
        onConfirm={() => {
          if (cancelTarget) {
            cancelMutation.mutate(cancelTarget.id, { onSuccess: () => setCancelTarget(null) });
          }
        }}
        isLoading={cancelMutation.isPending}
      />
    </div>
  );
}
