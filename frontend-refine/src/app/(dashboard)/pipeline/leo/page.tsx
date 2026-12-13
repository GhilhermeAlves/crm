"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { ArrowLeft } from "lucide-react";
import { t } from "@/i18n";
import { LionIcon } from "@/components/brand/LionIcon";
import { ErrorCard } from "@/components/common/ErrorCard";
import { PageTitle } from "@/components/common/PageTitle";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { usePipelines } from "@/features/sales/pipeline/hooks/usePipelines";
import { usePipelineAiGuide, useSavePipelineAiGuide } from "@/features/sales/pipeline/hooks/useLeo";
import { guideTemplate } from "@/features/sales/pipeline/utils/leoGuide";
import { AiPipelineLimitNotice } from "@/features/automation/ai/components/AiPipelineLimitNotice";

const MAX = 20000;

/** Documentação do pipeline para o Léo: "/pipeline/leo?pipeline=<id>". */
export default function PipelineLeoPage() {
  const { user } = useAuth();
  const companyId = user?.companyId ?? null;
  const { can } = useAuthorization();
  const allowed = can("pipeline:page:view");
  const canEdit = can("pipeline:update");
  const pipelines = usePipelines(allowed ? companyId : null);
  const [wanted, setWanted] = useState<string | null>(null);
  useEffect(() => {
    setWanted(new URLSearchParams(window.location.search).get("pipeline"));
  }, []);
  const active = (pipelines.data ?? []).filter((p) => p.active);
  const pipeline = active.find((p) => p.id === wanted) ?? active[0] ?? null;
  const guide = usePipelineAiGuide(companyId, pipeline?.id ?? null);
  const save = useSavePipelineAiGuide(companyId, pipeline?.id ?? null);
  const [text, setText] = useState("");
  useEffect(() => {
    if (guide.data) setText(guide.data.content);
  }, [guide.data]);

  if (!allowed) {
    return <p className="py-12 text-center text-muted-foreground">{t("playbook.forbidden")}</p>;
  }
  const failed = pipelines.isError ? pipelines : guide.isError ? guide : null;
  const stages = [...(pipeline?.stages ?? [])].sort((a, b) => a.order - b.order).map((s) => s.name);

  return (
    <div className="mx-auto w-full max-w-4xl space-y-4">
      <Button asChild variant="ghost" size="sm" className="-ml-3">
        <Link href="/pipeline">
          <ArrowLeft className="mr-2 h-4 w-4" />
          {t("leo.guide.back")}
        </Link>
      </Button>
      <div className="flex items-center gap-2">
        <LionIcon className="h-7 w-7" />
        <div>
          <PageTitle className="text-xl lg:text-xl">{t("leo.guide.title")}</PageTitle>
          {pipeline && (
            <p className="text-sm text-muted-foreground">
              {t("leo.guide.subtitle", { pipeline: pipeline.name })}
            </p>
          )}
        </div>
      </div>
      <AiPipelineLimitNotice />
      {failed ? (
        <ErrorCard message={failed.error?.message ?? ""} onRetry={() => failed.refetch()} />
      ) : !guide.data ? (
        <Skeleton className="h-96 w-full" />
      ) : (
        <form
          className="space-y-2"
          onSubmit={(e) => {
            e.preventDefault();
            save.mutate(text);
          }}
        >
          <div className="flex items-center justify-between gap-2">
            <label htmlFor="leo-guide" className="text-sm font-medium">
              {t("leo.guide.label")}
            </label>
            {canEdit && !text.trim() && (
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setText(guideTemplate(stages))}
              >
                {t("leo.guide.template")}
              </Button>
            )}
          </div>
          <Textarea
            id="leo-guide"
            rows={22}
            maxLength={MAX}
            readOnly={!canEdit}
            value={text}
            placeholder={t("leo.guide.placeholder")}
            onChange={(e) => setText(e.target.value)}
            className="font-mono text-sm"
          />
          <div className="flex items-center justify-between gap-2">
            <p className="text-xs text-muted-foreground">
              {canEdit
                ? t("leo.guide.chars", { n: text.length.toLocaleString("pt-BR") })
                : t("leo.guide.readOnly")}
            </p>
            {canEdit && (
              <Button
                type="submit"
                size="sm"
                disabled={save.isPending || text === guide.data.content}
              >
                {t("common.save")}
              </Button>
            )}
          </div>
        </form>
      )}
    </div>
  );
}
