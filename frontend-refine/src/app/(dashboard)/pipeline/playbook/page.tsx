"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { ArrowLeft } from "lucide-react";
import { t } from "@/i18n";
import { ErrorCard } from "@/components/common/ErrorCard";
import { PageTitle } from "@/components/common/PageTitle";
import { SkeletonTable } from "@/components/feedback/SkeletonTable";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { usePipelines } from "@/features/sales/pipeline/hooks/usePipelines";
import { PlaybookEditor } from "@/features/sales/playbook/components/PlaybookEditor";
import { usePlaybook } from "@/features/sales/playbook/hooks/usePlaybook";

/** Manual de vendas do funil: "/pipeline/playbook?pipeline=<id>". */
export default function PlaybookPage() {
  const { user } = useAuth();
  const companyId = user?.companyId ?? null;
  const { can } = useAuthorization();
  const allowed = can("pipeline:page:view");
  const pipelines = usePipelines(allowed ? companyId : null);
  const [wanted, setWanted] = useState<string | null>(null);
  useEffect(() => {
    setWanted(new URLSearchParams(window.location.search).get("pipeline"));
  }, []);

  const active = (pipelines.data ?? []).filter((pipeline) => pipeline.active);
  const pipeline = active.find((p) => p.id === wanted) ?? active[0] ?? null;
  const playbook = usePlaybook(companyId, pipeline?.id ?? null);
  const failed = pipelines.isError ? pipelines : playbook.isError ? playbook : null;

  if (!allowed) {
    return <p className="py-12 text-center text-muted-foreground">{t("playbook.forbidden")}</p>;
  }
  return (
    <div className="space-y-6">
      <div className="space-y-1">
        <Button asChild variant="ghost" size="sm" className="-ml-3">
          <Link href="/pipeline">
            <ArrowLeft className="mr-2 h-4 w-4" />
            {t("playbook.back")}
          </Link>
        </Button>
        <PageTitle>{t("playbook.title")}</PageTitle>
        <p className="text-sm text-muted-foreground">
          {pipeline ? t("playbook.subtitle", { funnel: pipeline.name }) : t("playbook.noFunnel")}
        </p>
      </div>
      {failed ? (
        <ErrorCard message={t("playbook.loadError")} onRetry={() => failed.refetch()} />
      ) : pipeline && playbook.data ? (
        <PlaybookEditor
          key={pipeline.id}
          companyId={companyId}
          pipelineId={pipeline.id}
          stages={[...pipeline.stages].sort((a, b) => a.order - b.order)}
          playbook={playbook.data}
          canEdit={can("pipeline:update")}
        />
      ) : (
        (pipelines.isLoading || playbook.isLoading) && <SkeletonTable rows={6} columns={2} />
      )}
    </div>
  );
}
