"use client";

import { useState } from "react";
import { ArrowDown, ArrowUp, Plus } from "lucide-react";
import { t } from "@/i18n";
import { ReasonList } from "@/components/common/ReasonList";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Skeleton } from "@/components/ui/skeleton";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { usePipelineSettings, useSavePipelineSettings } from "../hooks/useBoard";
import { useChangeOpportunityReason, useOpportunityReasons } from "../hooks/useOpportunities";
import { EntryRuleForm } from "./EntryRuleForm";
import { AutomationRuleForm } from "./AutomationRuleForm";
import type { PipelineSettings, ReasonKind, StageSettings } from "../types/pipeline.types";

const MAX_STAGES = 15;

type SettingsTab = "stages" | "reasons" | "entry" | "automation";

type Props = {
  companyId: string;
  pipelineId: string;
  onClose: () => void;
  /** Aba que abre primeiro. */
  tab?: SettingsTab;
};

/** Configuração do funil: nome, etapas, ordem e prazo para o selo de parada. */
export function PipelineSettingsDialog({ companyId, pipelineId, onClose, tab = "stages" }: Props) {
  const settings = usePipelineSettings(companyId, pipelineId);
  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent
        className="max-h-[90vh] max-w-3xl overflow-y-auto"
        aria-describedby={undefined}
      >
        <DialogHeader>
          <DialogTitle>{t("funnel.settings.title")}</DialogTitle>
        </DialogHeader>
        <Tabs defaultValue={tab}>
          <TabsList>
            <TabsTrigger value="stages">{t("funnel.settings.tabStages")}</TabsTrigger>
            <TabsTrigger value="reasons">{t("funnel.settings.tabReasons")}</TabsTrigger>
            <TabsTrigger value="entry">{t("funnel.settings.tabEntry")}</TabsTrigger>
            <TabsTrigger value="automation">Automático</TabsTrigger>
          </TabsList>
          <TabsContent value="stages" forceMount className="pt-2 data-[state=inactive]:hidden">
            {settings.data ? (
              <SettingsForm
                companyId={companyId}
                pipelineId={pipelineId}
                initial={settings.data}
                onClose={onClose}
              />
            ) : settings.isError ? (
              <p role="alert" className="text-sm text-destructive">
                {t("funnel.settings.loadError")}
              </p>
            ) : (
              <Skeleton className="h-64 w-full" />
            )}
          </TabsContent>
          <TabsContent
            value="reasons"
            forceMount
            className="space-y-6 pt-2 data-[state=inactive]:hidden"
          >
            <p className="text-sm text-muted-foreground">{t("funnel.reasons.hint")}</p>
            <ReasonsSection companyId={companyId} kind="WON" title={t("funnel.reasons.won")} />
            <ReasonsSection companyId={companyId} kind="LOST" title={t("funnel.reasons.lost")} />
          </TabsContent>
          <TabsContent value="entry" forceMount className="pt-2 data-[state=inactive]:hidden">
            <EntryRuleForm companyId={companyId} pipelineId={pipelineId} />
          </TabsContent>
          <TabsContent value="automation" forceMount className="pt-2 data-[state=inactive]:hidden">
            <AutomationRuleForm companyId={companyId} pipelineId={pipelineId} />
          </TabsContent>
        </Tabs>
      </DialogContent>
    </Dialog>
  );
}

function ReasonsSection({
  companyId,
  kind,
  title,
}: {
  companyId: string;
  kind: ReasonKind;
  title: string;
}) {
  const { data: reasons = [], isLoading, isError } = useOpportunityReasons(companyId, kind);
  const change = useChangeOpportunityReason(companyId, kind);
  return (
    <section aria-label={title} className="space-y-2">
      <h3 className="text-sm font-semibold">{title}</h3>
      <ReasonList
        reasons={reasons}
        isLoading={isLoading}
        isError={isError}
        canEdit
        change={change}
        removeText={(name) => t("funnel.reasons.removeText", { name })}
      />
    </section>
  );
}

/** "" = sem valor. */
const toDays = (value: string): number | null => (value === "" ? null : Number(value));

function SettingsForm({
  companyId,
  pipelineId,
  initial,
  onClose,
}: Props & { initial: PipelineSettings }) {
  const [form, setForm] = useState(initial);
  const save = useSavePipelineSettings(companyId, pipelineId);

  const setStage = (index: number, change: Partial<StageSettings>) =>
    setForm({
      ...form,
      stages: form.stages.map((stage, i) => (i === index ? { ...stage, ...change } : stage)),
    });

  const shift = (index: number, step: -1 | 1) => {
    const stages = [...form.stages];
    [stages[index], stages[index + step]] = [stages[index + step], stages[index]];
    setForm({ ...form, stages });
  };

  return (
    <form
      className="space-y-4"
      onSubmit={(e) => {
        e.preventDefault();
        save.mutate(form, { onSuccess: onClose });
      }}
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <div className="space-y-2">
          <Label htmlFor="funnel-name">{t("funnel.settings.name")}</Label>
          <Input
            id="funnel-name"
            required
            maxLength={100}
            value={form.name}
            onChange={(e) => setForm({ ...form, name: e.target.value })}
          />
        </div>
        <div className="space-y-2">
          <Label htmlFor="funnel-stale">{t("funnel.settings.staleDays")}</Label>
          <Input
            id="funnel-stale"
            type="number"
            min={0}
            max={365}
            placeholder={t("funnel.settings.staleOff")}
            value={form.staleDays ?? ""}
            onChange={(e) => setForm({ ...form, staleDays: toDays(e.target.value) })}
          />
        </div>
      </div>
      <p className="text-sm text-muted-foreground">{t("funnel.settings.hint")}</p>
      <ol className="space-y-2">
        {form.stages.map((stage, index) => {
          const position = index + 1;
          return (
            <li key={stage.id ?? `new-${index}`} className="flex flex-wrap items-center gap-2">
              <input
                type="color"
                className="h-9 w-9 rounded border border-input bg-background p-1"
                aria-label={t("funnel.settings.stageColor", { n: position })}
                value={stage.color ?? "#94a3b8"}
                onChange={(e) => setStage(index, { color: e.target.value })}
              />
              <Input
                className="h-9 min-w-40 flex-1"
                required
                maxLength={100}
                aria-label={t("funnel.settings.stageName", { n: position })}
                value={stage.name}
                onChange={(e) => setStage(index, { name: e.target.value })}
              />
              <label className="flex items-center gap-1 text-xs text-muted-foreground">
                {t("funnel.settings.chance")}
                <Input
                  className="h-9 w-20"
                  type="number"
                  required
                  min={0}
                  max={100}
                  aria-label={t("funnel.settings.stageChance", { n: position })}
                  value={Number.isNaN(stage.probability) ? "" : stage.probability}
                  onChange={(e) => setStage(index, { probability: e.target.valueAsNumber })}
                />
              </label>
              <label className="flex items-center gap-1 text-xs text-muted-foreground">
                {t("funnel.settings.stale")}
                <Input
                  className="h-9 w-20"
                  type="number"
                  min={0}
                  max={365}
                  aria-label={t("funnel.settings.stageStale", { n: position })}
                  placeholder={form.staleDays ? String(form.staleDays) : "—"}
                  value={stage.staleDays ?? ""}
                  onChange={(e) => setStage(index, { staleDays: toDays(e.target.value) })}
                />
              </label>
              <Button
                type="button"
                variant="ghost"
                size="icon"
                className="h-8 w-8"
                disabled={index === 0}
                aria-label={t("funnel.settings.stageUp", { n: position })}
                onClick={() => shift(index, -1)}
              >
                <ArrowUp className="h-4 w-4" />
              </Button>
              <Button
                type="button"
                variant="ghost"
                size="icon"
                className="h-8 w-8"
                disabled={index === form.stages.length - 1}
                aria-label={t("funnel.settings.stageDown", { n: position })}
                onClick={() => shift(index, 1)}
              >
                <ArrowDown className="h-4 w-4" />
              </Button>
              {form.stages.length > 1 && (
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  onClick={() =>
                    setForm({ ...form, stages: form.stages.filter((_, i) => i !== index) })
                  }
                >
                  {t("common.remove")}
                </Button>
              )}
            </li>
          );
        })}
      </ol>
      <Button
        type="button"
        variant="outline"
        size="sm"
        disabled={form.stages.length >= MAX_STAGES}
        onClick={() =>
          setForm({
            ...form,
            stages: [
              ...form.stages,
              { id: null, name: "", color: null, probability: 0, staleDays: null },
            ],
          })
        }
      >
        <Plus className="mr-2 h-4 w-4" />
        {t("funnel.settings.addStage")}
      </Button>
      <div className="flex justify-end gap-2">
        <Button type="button" variant="outline" onClick={onClose}>
          {t("common.cancel")}
        </Button>
        <Button type="submit" disabled={save.isPending}>
          {t("common.save")}
        </Button>
      </div>
    </form>
  );
}
