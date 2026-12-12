"use client";

import { ClosedOpportunities } from "@/features/sales/pipeline/components/ClosedOpportunitiesTable";
import { useEffect, useMemo, useRef, useState } from "react";
import Link from "next/link";
import { BookOpen, Plus, Settings, ShieldOff, Target } from "lucide-react";
import { t } from "@/i18n";
import { useDebouncedValue } from "@/hooks/useDebouncedValue";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useCreatePipeline, usePipelines } from "@/features/sales/pipeline/hooks/usePipelines";
import {
  useCreateOpportunity,
  useDeleteOpportunity,
  useReopenOpportunity,
} from "@/features/sales/pipeline/hooks/useOpportunities";
import {
  useBoard,
  useMoveCard,
  useOpportunityAssignees,
} from "@/features/sales/pipeline/hooks/useBoard";
import { useOpportunityPermissions } from "@/features/sales/pipeline/schemas/pipeline.schema";
import type {
  BoardCard,
  BoardFilters,
  NewLead,
  ReasonKind,
} from "@/features/sales/pipeline/types/pipeline.types";
import { useNewLeads } from "@/features/sales/pipeline/hooks/useLeadEntry";
import { useUpdateLead } from "@/features/sales/leads/hooks/useLeads";
import { NewLeadsColumn } from "@/features/sales/pipeline/components/NewLeadsColumn";
import { ConvertLeadDialog } from "@/features/sales/pipeline/components/ConvertLeadDialog";
import { isStageColumn } from "@/features/sales/pipeline/utils/board";
import { BoardToolbar, type BoardShow } from "@/features/sales/pipeline/components/BoardToolbar";
import { PipelineSettingsDialog } from "@/features/sales/pipeline/components/PipelineSettingsDialog";
import { PipelineBoard } from "@/features/sales/pipeline/components/PipelineBoard";
import { PipelineSidebar } from "@/features/sales/pipeline/components/PipelineSidebar";
import { CreateOpportunityDialog } from "@/features/sales/pipeline/components/CreateOpportunityDialog";
import { ConcludeDialog } from "@/features/sales/pipeline/components/ConcludeDialog";
import { OpportunityDialog } from "@/features/sales/pipeline/components/detail/OpportunityDialog";
import { opportunityLink } from "@/features/sales/pipeline/utils/link";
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
  const leads = useNewLeads(companyId, activePipeline?.id ?? null, limit, can("lead:read"));
  const updateLead = useUpdateLead(companyId);
  const { data: people = [] } = useOpportunityAssignees(companyId);

  const columns = board.data?.columns ?? [];
  const openCount = columns
    .filter((column) => isStageColumn(column.key))
    .reduce((sum, column) => sum + column.total, 0);
  const openValue = columns
    .filter((column) => isStageColumn(column.key))
    .reduce((sum, column) => sum + column.value, 0);
  const [show, setShow] = useState<BoardShow>("OPEN");
  const filtering = !!(
    filters.q ||
    filters.assignedTo ||
    filters.unassigned ||
    filters.stale ||
    filters.from ||
    filters.to
  );
  const nothingYet =
    !filtering && !q && !leads.data?.total && columns.every((column) => column.total === 0);
  const hasMore =
    columns.some((column) => column.total > column.cards.length) ||
    (!!leads.data && leads.data.total > leads.data.leads.length);

  const createOpportunity = useCreateOpportunity(companyId, activePipeline?.id ?? null);
  const moveCard = useMoveCard(companyId, activePipeline?.id ?? null);
  const reopen = useReopenOpportunity(companyId);
  const deleteOpportunity = useDeleteOpportunity(companyId);

  const [createOpen, setCreateOpen] = useState(false);
  // Etapa escolhida no "+ Novo negócio" da coluna; sem ela, o negócio entra na primeira etapa.
  const [createStage, setCreateStage] = useState<string | null>(null);
  const openCreate = (stageId: string | null = null) => {
    setCreateStage(stageId);
    setCreateOpen(true);
  };
  const [concluding, setConcluding] = useState<{
    card: { id: string; title: string };
    kind: ReasonKind;
  } | null>(null);
  const [openId, setOpenId] = useState<string | null>(null);
  // "/pipeline?opportunity=<id>" abre a ficha; o endereço acompanha a ficha aberta.
  useEffect(() => {
    setOpenId(new URLSearchParams(window.location.search).get("opportunity"));
  }, []);
  const openDetails = (id: string | null) => {
    setOpenId(id);
    window.history.replaceState(null, "", id ? opportunityLink(id) : window.location.pathname);
  };
  const [converting, setConverting] = useState<NewLead | null>(null);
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
    <div className="flex gap-4 lg:h-[calc(100dvh-7.5rem)]">
      {activePipelines.length > 0 && (
        <PipelineSidebar
          pipelines={activePipelines}
          activeId={activePipeline?.id ?? null}
          activeCount={openCount}
          onSelect={setSelectedPipelineId}
          creating={createPipeline.isPending}
          onCreate={
            canManagePipeline
              ? (name) =>
                  createPipeline.mutate(
                    { name },
                    { onSuccess: (created) => setSelectedPipelineId(created.id) },
                  )
              : undefined
          }
        />
      )}
      <div className="flex min-h-0 min-w-0 flex-1 flex-col gap-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="min-w-0 space-y-1">
            <PageTitle>{activePipeline?.name ?? "Negociações"}</PageTitle>
            <p className="text-sm text-muted-foreground">
              Acompanhe oportunidades e o pipeline comercial.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            {activePipelines.length > 1 && (
              <Select
                value={activePipeline?.id ?? ""}
                onValueChange={(id) => setSelectedPipelineId(id)}
              >
                <SelectTrigger className="w-56 lg:hidden">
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
            {activePipeline && (
              <Button asChild variant="outline">
                <Link href={`/pipeline/playbook?pipeline=${activePipeline.id}`}>
                  <BookOpen className="mr-2 h-4 w-4" />
                  {t("playbook.title")}
                </Link>
              </Button>
            )}
            {canManagePipeline && activePipeline && (
              <Button variant="outline" onClick={() => setConfiguring(true)}>
                <Settings className="mr-2 h-4 w-4" />
                {t("funnel.settings.open")}
              </Button>
            )}
            {canCreate && (
              <Button onClick={() => openCreate()} disabled={!activePipeline}>
                <Plus className="mr-2 h-4 w-4" />
                Novo negócio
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
          <div className="flex min-h-0 flex-1 flex-col gap-3">
            {nothingYet && show === "OPEN" ? (
              <Card>
                <CardContent>
                  <EmptyState
                    icon={<Target className="h-8 w-8" />}
                    title="Nenhuma oportunidade"
                    description="Crie sua primeira oportunidade para começar a acompanhar o pipeline comercial."
                    action={
                      canCreate ? (
                        <Button variant="outline" size="sm" onClick={() => openCreate()}>
                          Nova oportunidade
                        </Button>
                      ) : undefined
                    }
                  />
                </CardContent>
              </Card>
            ) : (
              <>
                {activePipeline && (
                  <BoardToolbar
                    filters={filters}
                    people={people}
                    onChange={setFilters}
                    pipelineId={activePipeline.id}
                    show={show}
                    onShowChange={setShow}
                    summary={{ count: openCount, value: openValue }}
                  />
                )}
                {show === "CLOSED" ? (
                  <>
                    {activePipeline && (
                      <ClosedOpportunities
                        companyId={companyId}
                        pipelineId={activePipeline.id}
                        canReopen={canWin || canLose}
                        onOpen={openDetails}
                      />
                    )}
                  </>
                ) : (
                  <>
                    <PipelineBoard
                      board={{ columns }}
                      leading={
                        leads.data &&
                        !filtering && (
                          <NewLeadsColumn
                            data={leads.data}
                            onConvert={canCreate ? setConverting : undefined}
                            onDiscard={
                              can("lead:update")
                                ? (lead) =>
                                    updateLead.mutate({
                                      id: lead.id,
                                      data: { status: "UNQUALIFIED" },
                                    })
                                : undefined
                            }
                          />
                        )
                      }
                      manualOrder={filters.sort === "POSITION"}
                      canMove={canMove}
                      canWin={canWin}
                      canLose={canLose}
                      canDelete={canDelete}
                      onMove={(card, stageId, afterId) =>
                        moveCard.mutate({ card, stageId, afterId })
                      }
                      onWin={(card) => setConcluding({ card, kind: "WON" })}
                      onLost={(card) => setConcluding({ card, kind: "LOST" })}
                      onDelete={setToDelete}
                      onOpen={(card) => openDetails(card.id)}
                      onReopen={(card) => reopen.mutate(card.id)}
                      onCreate={canCreate ? (stageId) => openCreate(stageId) : undefined}
                    />
                    {hasMore && limit < MAX_CARDS && (
                      <Button
                        variant="outline"
                        size="sm"
                        onClick={() => setLimit(limit + PAGE_SIZE)}
                      >
                        {t("funnel.more")}
                      </Button>
                    )}
                  </>
                )}
              </>
            )}
          </div>
        )}
      </div>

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
            createOpportunity.mutate(values, {
              onSuccess: (created) => {
                setCreateOpen(false);
                // Criado pela coluna: leva para a etapa dela.
                if (createStage && created.stageId !== createStage) {
                  moveCard.mutate({
                    card: { id: created.id, stageId: created.stageId } as BoardCard,
                    stageId: createStage,
                  });
                }
              },
            })
          }
        />
      )}

      {openId && (
        <OpportunityDialog
          companyId={companyId}
          id={openId}
          onConclude={(card, kind) => setConcluding({ card, kind })}
          onClose={() => openDetails(null)}
        />
      )}

      {converting && (
        <ConvertLeadDialog
          companyId={companyId}
          pipelineId={activePipeline?.id ?? null}
          lead={converting}
          onClose={() => setConverting(null)}
        />
      )}

      {concluding && (
        <ConcludeDialog
          companyId={companyId}
          opportunity={concluding.card}
          kind={concluding.kind}
          onClose={() => setConcluding(null)}
        />
      )}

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
