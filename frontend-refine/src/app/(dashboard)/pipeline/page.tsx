"use client";

import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { ClosedOpportunities } from "@/features/sales/pipeline/components/ClosedOpportunitiesTable";
import { useEffect, useMemo, useRef, useState } from "react";
import { Plus, Settings, ShieldOff, Target } from "lucide-react";
import { t } from "@/i18n";
import { useDebouncedValue } from "@/hooks/useDebouncedValue";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useCreatePipeline, usePipelines } from "@/features/sales/pipeline/hooks/usePipelines";
import {
  useCreateOpportunity,
  useDeleteOpportunity,
  useMarkLostOpportunity,
  useMarkWonOpportunity,
} from "@/features/sales/pipeline/hooks/useOpportunities";
import {
  useBoard,
  useMoveCard,
  useOpportunityAssignees,
} from "@/features/sales/pipeline/hooks/useBoard";
import { useOpportunityPermissions } from "@/features/sales/pipeline/schemas/pipeline.schema";
import type { BoardCard, BoardFilters } from "@/features/sales/pipeline/types/pipeline.types";
import { isStageColumn } from "@/features/sales/pipeline/utils/board";
import { BoardToolbar } from "@/features/sales/pipeline/components/BoardToolbar";
import { PipelineSettingsDialog } from "@/features/sales/pipeline/components/PipelineSettingsDialog";
import { PipelineBoard } from "@/features/sales/pipeline/components/PipelineBoard";
import { CreateOpportunityDialog } from "@/features/sales/pipeline/components/CreateOpportunityDialog";
import { LostReasonDialog } from "@/features/sales/pipeline/components/LostReasonDialog";
import { PageTitle } from "@/components/common/PageTitle";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { EmptyState } from "@/components/common/EmptyState";
import { ErrorCard } from "@/components/common/ErrorCard";
import { SkeletonTable } from "@/components/feedback/SkeletonTable";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";

const PAGE_SIZE = 50;
const MAX_CARDS = 500;

export default function PipelinePage() {
  const { user } = useAuth();
  const { can } = useAuthorization();
  const companyId = user?.companyId ?? null;
  const { canCreate, canMove, canWin, canLose, canDelete } = useOpportunityPermissions();

  const {
    data: pipelines,
    isLoading: pipelinesLoading,
    error: pipelinesError,
    refetch: refetchPipelines,
  } = usePipelines(companyId);

  // Empresa sem nenhum pipeline: cria o funil padrão uma única vez.
  const createPipeline = useCreatePipeline(companyId);
  const autoCreateTried = useRef(false);
  const canManagePipeline = can("pipeline:update");
  useEffect(() => {
    if (
      autoCreateTried.current ||
      !canManagePipeline ||
      pipelinesLoading ||
      pipelinesError ||
      !pipelines ||
      pipelines.length > 0
    ) {
      return;
    }
    autoCreateTried.current = true;
    createPipeline.mutate({ name: "Funil comercial" });
  }, [canManagePipeline, pipelines, pipelinesLoading, pipelinesError, createPipeline]);

  const activePipelines = useMemo(() => (pipelines ?? []).filter((p) => p.active), [pipelines]);
  const [selectedPipelineId, setSelectedPipelineId] = useState<string | null>(null);

  const activePipeline = useMemo(() => {
    if (selectedPipelineId) {
      return activePipelines.find((p) => p.id === selectedPipelineId) ?? activePipelines[0] ?? null;
    }
    return activePipelines[0] ?? null;
  }, [activePipelines, selectedPipelineId]);

  const [filters, setFilters] = useState<BoardFilters>({ sort: "POSITION" });
  const [limit, setLimit] = useState(PAGE_SIZE);
  const q = useDebouncedValue(filters.q, 300);
  const board = useBoard(companyId, activePipeline?.id ?? null, { ...filters, q }, limit);
  const { data: people = [] } = useOpportunityAssignees(companyId);

  const columns = board.data?.columns ?? [];
  const openCount = columns
    .filter((column) => isStageColumn(column.key))
    .reduce((sum, column) => sum + column.total, 0);
  const filtering = !!(
    filters.q ||
    filters.assignedTo ||
    filters.unassigned ||
    filters.stale ||
    filters.from ||
    filters.to
  );
  const nothingYet = !filtering && !q && columns.every((column) => column.total === 0);
  const hasMore = columns.some((column) => column.total > column.cards.length);

  const createOpportunity = useCreateOpportunity(companyId, activePipeline?.id ?? null);
  const moveCard = useMoveCard(companyId, activePipeline?.id ?? null);
  const markWon = useMarkWonOpportunity(companyId);
  const markLost = useMarkLostOpportunity(companyId);
  const deleteOpportunity = useDeleteOpportunity(companyId);

  const [createOpen, setCreateOpen] = useState(false);
  const [losing, setLosing] = useState<BoardCard | null>(null);
  const [toDelete, setToDelete] = useState<BoardCard | null>(null);
  const [configuring, setConfiguring] = useState(false);

  const isLoading = pipelinesLoading || board.isLoading || createPipeline.isPending;
  const error = pipelinesError ?? board.error;

  const handleRetry = () => {
    if (pipelinesError) refetchPipelines();
    if (board.error) board.refetch();
  };

  if (!can("pipeline:page:view")) {
    return (
      <Card>
        <CardContent className="flex flex-col items-center py-12 text-muted-foreground">
          <ShieldOff className="mb-4 h-10 w-10 opacity-50" />
          <p>Você não tem permissão para acessar a página de Negociações.</p>
        </CardContent>
      </Card>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="space-y-1">
          <PageTitle>Negociações</PageTitle>
          <p className="text-sm text-muted-foreground">
            Acompanhe oportunidades e o pipeline comercial.
          </p>
        </div>
        <div className="flex items-center gap-3">
          {activePipelines.length > 1 && (
            <Select
              value={activePipeline?.id ?? ""}
              onValueChange={(id) => setSelectedPipelineId(id)}
            >
              <SelectTrigger className="w-56">
                <SelectValue placeholder="Selecione o pipeline" />
              </SelectTrigger>
              <SelectContent>
                {activePipelines.map((pipeline) => (
                  <SelectItem key={pipeline.id} value={pipeline.id}>
                    {pipeline.name}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          )}
          {canManagePipeline && activePipeline && (
            <Button variant="outline" onClick={() => setConfiguring(true)}>
              <Settings className="mr-2 h-4 w-4" />
              {t("funnel.settings.open")}
            </Button>
          )}
          {canCreate && (
            <Button onClick={() => setCreateOpen(true)} disabled={!activePipeline}>
              <Plus className="mr-2 h-4 w-4" />
              Nova oportunidade
            </Button>
          )}
        </div>
      </div>

      {isLoading ? (
        <SkeletonTable rows={6} columns={4} />
      ) : error ? (
        <ErrorCard message={error.message} onRetry={handleRetry} />
      ) : activePipelines.length === 0 ? (
        <Card>
          <CardContent>
            <EmptyState
              icon={<Target className="h-8 w-8" />}
              title="Nenhum pipeline"
              description={
                canManagePipeline
                  ? "Não foi possível criar o funil padrão. Recarregue a página."
                  : "Peça a um administrador para abrir esta página e criar o funil comercial."
              }
            />
          </CardContent>
        </Card>
      ) : (
        <Tabs defaultValue="open" className="space-y-4">
          <TabsList>
            <TabsTrigger value="open">Em andamento ({openCount})</TabsTrigger>
            <TabsTrigger value="closed">Concluídas</TabsTrigger>
          </TabsList>
          <TabsContent value="open" className="space-y-4">
            {nothingYet ? (
              <Card>
                <CardContent>
                  <EmptyState
                    icon={<Target className="h-8 w-8" />}
                    title="Nenhuma oportunidade"
                    description="Crie sua primeira oportunidade para começar a acompanhar o pipeline comercial."
                    action={
                      canCreate ? (
                        <Button variant="outline" size="sm" onClick={() => setCreateOpen(true)}>
                          Nova oportunidade
                        </Button>
                      ) : undefined
                    }
                  />
                </CardContent>
              </Card>
            ) : (
              <>
                <BoardToolbar filters={filters} people={people} onChange={setFilters} />
                <PipelineBoard
                  board={{ columns }}
                  manualOrder={filters.sort === "POSITION"}
                  canMove={canMove}
                  canWin={canWin}
                  canLose={canLose}
                  canDelete={canDelete}
                  onMove={(card, stageId, afterId) => moveCard.mutate({ card, stageId, afterId })}
                  onWin={(card) => markWon.mutate(card.id)}
                  onLost={setLosing}
                  onDelete={setToDelete}
                />
                {hasMore && limit < MAX_CARDS && (
                  <Button variant="outline" size="sm" onClick={() => setLimit(limit + PAGE_SIZE)}>
                    {t("funnel.more")}
                  </Button>
                )}
              </>
            )}
          </TabsContent>
          <TabsContent value="closed">
            {activePipeline && (
              <ClosedOpportunities companyId={companyId} pipelineId={activePipeline.id} />
            )}
          </TabsContent>
        </Tabs>
      )}

      {configuring && companyId && activePipeline && (
        <PipelineSettingsDialog
          companyId={companyId}
          pipelineId={activePipeline.id}
          onClose={() => setConfiguring(false)}
        />
      )}

      {activePipeline && (
        <CreateOpportunityDialog
          open={createOpen}
          onOpenChange={setCreateOpen}
          isLoading={createOpportunity.isPending}
          onSubmit={(values) =>
            createOpportunity.mutate(values, { onSuccess: () => setCreateOpen(false) })
          }
        />
      )}

      <LostReasonDialog
        open={!!losing}
        onOpenChange={(open) => !open && setLosing(null)}
        isLoading={markLost.isPending}
        onConfirm={(reason) => {
          if (losing) markLost.mutate({ id: losing.id, lossReason: reason });
          setLosing(null);
        }}
      />

      <ConfirmDialog
        open={!!toDelete}
        onOpenChange={(open) => !open && setToDelete(null)}
        title="Excluir oportunidade"
        description={`Excluir a oportunidade "${toDelete?.title}"? Essa ação não pode ser desfeita.`}
        confirmLabel="Excluir"
        variant="destructive"
        isLoading={deleteOpportunity.isPending}
        onConfirm={() => {
          if (toDelete) deleteOpportunity.mutate(toDelete.id);
          setToDelete(null);
        }}
      />
    </div>
  );
}
