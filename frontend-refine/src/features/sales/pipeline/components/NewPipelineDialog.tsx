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
import { Switch } from "@/components/ui/switch";
import type { CreatePipelineRequest, PipelineDisplay, PipelineKind } from "../types/pipeline.types";
import { CLOSING_COLORS, ITEM_LABELS } from "../utils/pipelineDisplay";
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
  const [groupName, setGroupName] = useState("");
  const [kind, setKind] = useState<PipelineKind>("SALES");
  const [label, setLabel] = useState<string>("DEFAULT");
  const [custom, setCustom] = useState({ one: "", many: "" });
  const [won, setWon] = useState({ show: true, name: "Ganho", color: "#22c55e" });
  const [lost, setLost] = useState({ show: true, name: "Perdido", color: "#ef4444" });

  const pick = (template: PipelineTemplate) => {
    const same = chosen?.key === template.key;
    setChosen(same ? null : template);
    if (!same && (!name.trim() || PIPELINE_TEMPLATES.some((tp) => tp.name === name))) {
      setName(template.name);
    }
  };

  const buildDisplay = (): PipelineDisplay => {
    const preset = ITEM_LABELS.find((item) => item.key === label);
    const names =
      label === "CUSTOM"
        ? { one: custom.one.trim() || null, many: custom.many.trim() || null }
        : label === "DEFAULT" || !preset
          ? { one: null, many: null }
          : { one: preset.one, many: preset.many };
    const sales = kind === "SALES";
    return {
      groupName: groupName.trim() || null,
      kind,
      itemLabel: names.one,
      itemPlural: names.many,
      showWon: sales && won.show,
      wonName: won.name.trim() || null,
      wonColor: won.color,
      showLost: sales && lost.show,
      lostName: lost.name.trim() || null,
      lostColor: lost.color,
    };
  };

  const submit = (e: FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    onCreate({
      name: name.trim(),
      description: description.trim() || undefined,
      stages: chosen ? templateStages(chosen) : undefined,
      display: buildDisplay(),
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
      <DialogContent className="max-h-[90vh] max-w-xl overflow-y-auto">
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
          <label className="block space-y-1 text-sm">
            <span>{t("funnel.newPipeline.group")}</span>
            <Input
              value={groupName}
              maxLength={60}
              placeholder={t("funnel.newPipeline.groupHint")}
              onChange={(e) => setGroupName(e.target.value)}
              aria-label={t("funnel.newPipeline.group")}
            />
          </label>

          <fieldset className="space-y-1 text-sm">
            <legend>{t("funnel.newPipeline.kind")}</legend>
            <div className="flex gap-2 pt-1">
              {(["SALES", "MANAGEMENT"] as const).map((option) => (
                <Chip key={option} active={kind === option} onClick={() => setKind(option)}>
                  {t(`funnel.newPipeline.kind${option}`)}
                </Chip>
              ))}
            </div>
            <p className="text-xs text-muted-foreground">
              {t(`funnel.newPipeline.kind${kind}Hint`)}
            </p>
          </fieldset>

          <fieldset className="space-y-1 text-sm">
            <legend>{t("funnel.newPipeline.itemName")}</legend>
            <div className="flex flex-wrap gap-2 pt-1">
              {ITEM_LABELS.map((item) => (
                <Chip key={item.key} active={label === item.key} onClick={() => setLabel(item.key)}>
                  {item.key === "DEFAULT"
                    ? t("funnel.newPipeline.itemDefault")
                    : item.one[0].toUpperCase() + item.one.slice(1)}
                </Chip>
              ))}
              <Chip active={label === "CUSTOM"} onClick={() => setLabel("CUSTOM")}>
                {t("funnel.newPipeline.itemCustom")}
              </Chip>
            </div>
            {label === "CUSTOM" && (
              <div className="grid grid-cols-2 gap-2 pt-1">
                <Input
                  value={custom.one}
                  maxLength={30}
                  placeholder={t("funnel.newPipeline.itemOne")}
                  aria-label={t("funnel.newPipeline.itemOne")}
                  onChange={(e) => setCustom({ ...custom, one: e.target.value })}
                />
                <Input
                  value={custom.many}
                  maxLength={30}
                  placeholder={t("funnel.newPipeline.itemMany")}
                  aria-label={t("funnel.newPipeline.itemMany")}
                  onChange={(e) => setCustom({ ...custom, many: e.target.value })}
                />
              </div>
            )}
            <p className="text-xs text-muted-foreground">{t("funnel.newPipeline.itemHint")}</p>
          </fieldset>

          {kind === "SALES" && (
            <fieldset className="space-y-2 text-sm">
              <legend>{t("funnel.newPipeline.closing")}</legend>
              <ClosingColumn
                label={t("funnel.newPipeline.showWon")}
                nameLabel={t("funnel.newPipeline.wonName")}
                value={won}
                onChange={setWon}
              />
              <ClosingColumn
                label={t("funnel.newPipeline.showLost")}
                nameLabel={t("funnel.newPipeline.lostName")}
                value={lost}
                onChange={setLost}
              />
              <p className="text-xs text-muted-foreground">{t("funnel.newPipeline.closingHint")}</p>
            </fieldset>
          )}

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

function Chip({
  active,
  onClick,
  children,
}: {
  active: boolean;
  onClick: () => void;
  children: React.ReactNode;
}) {
  return (
    <button
      type="button"
      aria-pressed={active}
      onClick={onClick}
      className={cn(
        "rounded-full border px-3 py-1 text-xs transition-colors hover:bg-muted",
        active && "border-primary bg-primary/10 font-medium text-primary",
      )}
    >
      {active && "✓ "}
      {children}
    </button>
  );
}

type Closing = { show: boolean; name: string; color: string };

function ClosingColumn({
  label,
  nameLabel,
  value,
  onChange,
}: {
  label: string;
  nameLabel: string;
  value: Closing;
  onChange: (value: Closing) => void;
}) {
  return (
    <div className="space-y-2 rounded-lg border p-3">
      <label className="flex items-center gap-2 font-medium">
        <Switch checked={value.show} onCheckedChange={(show) => onChange({ ...value, show })} />
        {label}
      </label>
      {value.show && (
        <>
          <Input
            value={value.name}
            maxLength={40}
            aria-label={nameLabel}
            placeholder={nameLabel}
            onChange={(e) => onChange({ ...value, name: e.target.value })}
          />
          <div className="flex flex-wrap gap-1.5" role="radiogroup" aria-label={nameLabel}>
            {CLOSING_COLORS.map((color) => (
              <button
                key={color}
                type="button"
                role="radio"
                aria-checked={value.color === color}
                aria-label={color}
                onClick={() => onChange({ ...value, color })}
                className={cn(
                  "h-5 w-5 rounded-full border-2 border-transparent",
                  value.color === color && "border-foreground",
                )}
                style={{ backgroundColor: color }}
              />
            ))}
          </div>
        </>
      )}
    </div>
  );
}
