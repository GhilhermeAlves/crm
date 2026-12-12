"use client";

import { useState, type FormEvent } from "react";
import { Columns3 } from "lucide-react";
import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import type { CreatePipelineRequest } from "../types/pipeline.types";
import {
  PIPELINE_TEMPLATES,
  templateStages,
  type PipelineTemplate,
} from "../utils/pipelineTemplates";

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  creating?: boolean;
  onCreate: (data: CreatePipelineRequest) => void;
};

/** Novo pipeline a partir de um modelo pronto ou do zero (etapas padrão). */
export function NewPipelineDialog({ open, onOpenChange, creating, onCreate }: Props) {
  const [chosen, setChosen] = useState<PipelineTemplate | null>(null);
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");

  const pick = (template: PipelineTemplate) => {
    const same = chosen?.key === template.key;
    setChosen(same ? null : template);
    if (!same && (!name.trim() || PIPELINE_TEMPLATES.some((tp) => tp.name === name))) {
      setName(template.name);
    }
  };

  const submit = (e: FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    onCreate({
      name: name.trim(),
      description: description.trim() || undefined,
      stages: chosen ? templateStages(chosen) : undefined,
    });
  };

  const group = (key: PipelineTemplate["group"], title: string) => (
    <div className="space-y-2">
      <p className="text-xs font-medium text-muted-foreground">{title}</p>
      <div className="grid grid-cols-2 gap-2">
        {PIPELINE_TEMPLATES.filter((tp) => tp.group === key).map((tp) => (
          <button
            key={tp.key}
            type="button"
            aria-pressed={chosen?.key === tp.key}
            onClick={() => pick(tp)}
            className={cn(
              "rounded-lg border p-3 text-left transition-colors hover:bg-muted",
              chosen?.key === tp.key && "border-primary bg-primary/5 ring-1 ring-primary",
            )}
          >
            <p className="text-sm font-semibold">{tp.name}</p>
            <p className="mt-1 text-xs text-muted-foreground">{tp.stages.join(" › ")}</p>
          </button>
        ))}
      </div>
    </div>
  );

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[90vh] max-w-lg overflow-y-auto">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <Columns3 className="h-4 w-4" />
            {t("funnel.newPipeline.title")}
          </DialogTitle>
        </DialogHeader>
        <form onSubmit={submit} className="space-y-4">
          <p className="text-sm font-semibold">{t("funnel.newPipeline.fromTemplate")}</p>
          {group("MANAGEMENT", t("funnel.newPipeline.management"))}
          {group("SEGMENT", t("funnel.newPipeline.segment"))}
          <p className="text-sm text-muted-foreground">{t("funnel.newPipeline.orBlank")}</p>
          <label className="block space-y-1 text-sm">
            <span>{t("funnel.pipelines.name")}</span>
            <Input
              value={name}
              maxLength={100}
              onChange={(e) => setName(e.target.value)}
              aria-label={t("funnel.pipelines.name")}
            />
          </label>
          <label className="block space-y-1 text-sm">
            <span>{t("funnel.newPipeline.description")}</span>
            <Textarea
              rows={2}
              maxLength={500}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              aria-label={t("funnel.newPipeline.description")}
            />
          </label>
          <p className="text-xs text-muted-foreground">
            {chosen
              ? t("funnel.newPipeline.stagesOf", { stages: chosen.stages.join(", ") })
              : t("funnel.newPipeline.defaultStages")}
          </p>
          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              {t("common.cancel")}
            </Button>
            <Button type="submit" disabled={!name.trim() || creating}>
              {t("funnel.newPipeline.create")}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
