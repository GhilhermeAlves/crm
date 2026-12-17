"use client";

import { useRef, useState } from "react";
import { Plus, Sparkles, Trash2 } from "lucide-react";
import { useMutation } from "@tanstack/react-query";
import { toast } from "sonner";
import { t, type TextKey } from "@/i18n";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Checkbox } from "@/components/ui/checkbox";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { DateInput } from "@/components/ui/date-input";
import { useSavePlaybook } from "../hooks/usePlaybook";
import { PlaybookService } from "../services/playbook.service";
import {
  AiPipelineLimitNotice,
  usePipelineAiBlocked,
} from "@/features/automation/ai/components/AiPipelineLimitNotice";
import type { Playbook, PlaybookItemKind } from "../types/playbook.types";
import {
  emptyItem,
  isExpired,
  localDay,
  toDraft,
  toPlaybook,
  type DraftItem,
} from "../utils/playbook";

type Props = {
  companyId: string | null;
  pipelineId: string;
  stages: { id: string; name: string }[];
  playbook: Playbook;
  canEdit: boolean;
};

type Section = { kind: PlaybookItemKind; title: TextKey; hint: TextKey; add: TextKey };

const STAGE_SECTIONS: Section[] = [
  {
    kind: "QUESTION",
    title: "playbook.questions",
    hint: "playbook.questionsHint",
    add: "playbook.addQuestion",
  },
  { kind: "STEP", title: "playbook.steps", hint: "playbook.stepsHint", add: "playbook.addStep" },
];

const GENERAL_SECTIONS: Section[] = [
  {
    kind: "OBJECTION",
    title: "playbook.objections",
    hint: "playbook.objectionsHint",
    add: "playbook.addObjection",
  },
  { kind: "CASE", title: "playbook.cases", hint: "playbook.casesHint", add: "playbook.addCase" },
  {
    kind: "OFFER",
    title: "playbook.offers",
    hint: "playbook.offersHint",
    add: "playbook.addOffer",
  },
];

/** Manual inteiro do funil. Grava tudo de uma vez. */
export function PlaybookEditor({ companyId, pipelineId, stages, playbook, canEdit }: Props) {
  const [version, setVersion] = useState(playbook.version);
  const [items, setItems] = useState(() => toDraft(playbook));
  const [changed, setChanged] = useState(false);
  const nextKey = useRef(0);
  const save = useSavePlaybook(companyId, pipelineId);

  const edit = (next: DraftItem[]) => {
    setItems(next);
    setChanged(true);
  };
  /** Põe a sugestão da IA no editor; "refazer" troca as perguntas e passos da etapa. */
  const applyDraft = (
    stageId: string,
    draft: { questions: string[]; steps: string[] },
    replace: boolean,
  ) => {
    const fresh = (kind: PlaybookItemKind, body: string): DraftItem => ({
      ...emptyItem(`new-${nextKey.current++}`, kind, stageId),
      body,
      required: false,
    });
    const kept = replace ? items.filter((item) => item.stageId !== stageId) : items;
    edit([
      ...kept,
      ...draft.questions.map((body) => fresh("QUESTION", body)),
      ...draft.steps.map((body) => fresh("STEP", body)),
    ]);
  };
  const section = (info: Section, stageId: string | null) => (
    <ItemSection
      key={info.kind}
      info={info}
      items={items.filter((item) => item.kind === info.kind && item.stageId === stageId)}
      canEdit={canEdit}
      onAdd={() => edit([...items, emptyItem(`new-${nextKey.current++}`, info.kind, stageId)])}
      onChange={(key, change) =>
        edit(items.map((item) => (item.key === key ? { ...item, ...change } : item)))
      }
      onRemove={(key) => edit(items.filter((item) => item.key !== key))}
    />
  );

  return (
    <form
      className="space-y-4"
      onSubmit={(e) => {
        e.preventDefault();
        save.mutate(toPlaybook(version, items), {
          onSuccess: (saved) => {
            setVersion(saved.version);
            setItems(toDraft(saved));
            setChanged(false);
          },
        });
      }}
    >
      {/* Durante a gravação nada muda: a resposta substitui o que está na tela. */}
      <fieldset disabled={save.isPending} className="space-y-4">
        {stages.map((stage) => (
          <Card key={stage.id}>
            <CardHeader>
              <CardTitle className="flex items-center gap-2 text-base">
                {stage.name}
                {!items.some((item) => item.stageId === stage.id) && (
                  <Badge variant="outline">{t("playbook.nothing")}</Badge>
                )}
              </CardTitle>
              {canEdit && companyId && (
                <StageAi
                  companyId={companyId}
                  pipelineId={pipelineId}
                  stageId={stage.id}
                  current={items
                    .filter((item) => item.stageId === stage.id && item.body.trim())
                    .map((item) => item.body)}
                  onDraft={(draft, replace) => applyDraft(stage.id, draft, replace)}
                />
              )}
            </CardHeader>
            <CardContent className="grid gap-6 lg:grid-cols-2">
              {STAGE_SECTIONS.map((info) => section(info, stage.id))}
            </CardContent>
          </Card>
        ))}
        <Card>
          <CardHeader>
            <CardTitle className="text-base">{t("playbook.anyStage")}</CardTitle>
          </CardHeader>
          <CardContent className="space-y-6">
            {GENERAL_SECTIONS.map((info) => section(info, null))}
          </CardContent>
        </Card>
      </fieldset>
      {canEdit && (
        <div className="sticky bottom-0 flex items-center justify-end gap-3 border-t bg-background py-3">
          {changed && (
            <span className="text-sm text-muted-foreground">{t("playbook.unsaved")}</span>
          )}
          <Button type="submit" disabled={!changed || save.isPending}>
            {t("common.save")}
          </Button>
        </div>
      )}
    </form>
  );
}

function ItemSection({
  info,
  items,
  canEdit,
  onAdd,
  onChange,
  onRemove,
}: {
  info: Section;
  items: DraftItem[];
  canEdit: boolean;
  onAdd: () => void;
  onChange: (key: string, change: Partial<DraftItem>) => void;
  onRemove: (key: string) => void;
}) {
  return (
    <section className="space-y-2" aria-label={t(info.title)}>
      <h3 className="text-sm font-semibold">{t(info.title)}</h3>
      <p className="text-xs text-muted-foreground">{t(info.hint)}</p>
      <ul className="space-y-2">
        {items.map((item) => (
          <li key={item.key} className="flex items-start gap-2">
            {canEdit ? (
              <ItemFields item={item} onChange={(change) => onChange(item.key, change)} />
            ) : (
              <div className="min-w-0 flex-1 rounded-md border p-2 text-sm">
                {item.title && <p className="font-medium">{item.title}</p>}
                <p className="whitespace-pre-wrap break-words">{item.body}</p>
                {item.required && <Badge variant="outline">{t("playbook.required")}</Badge>}
              </div>
            )}
            {canEdit && (
              <Button
                type="button"
                variant="ghost"
                size="icon"
                className="h-8 w-8 shrink-0"
                aria-label={t("playbook.remove")}
                onClick={() => onRemove(item.key)}
              >
                <Trash2 className="h-4 w-4" />
              </Button>
            )}
          </li>
        ))}
      </ul>
      {canEdit && (
        <Button type="button" variant="outline" size="sm" onClick={onAdd}>
          <Plus className="mr-2 h-4 w-4" />
          {t(info.add)}
        </Button>
      )}
    </section>
  );
}

const TITLE_LABEL: Partial<Record<PlaybookItemKind, TextKey>> = {
  OBJECTION: "playbook.field.objection",
  CASE: "playbook.field.case",
  OFFER: "playbook.field.offer",
};
const BODY_LABEL: Record<PlaybookItemKind, TextKey> = {
  QUESTION: "playbook.field.question",
  STEP: "playbook.field.step",
  OBJECTION: "playbook.field.answer",
  CASE: "playbook.field.result",
  OFFER: "playbook.field.terms",
};

function ItemFields({
  item,
  onChange,
}: {
  item: DraftItem;
  onChange: (change: Partial<DraftItem>) => void;
}) {
  const titleLabel = TITLE_LABEL[item.kind];
  const bodyLabel = t(BODY_LABEL[item.kind]);
  const body = {
    "aria-label": bodyLabel,
    placeholder: bodyLabel,
    required: true,
    maxLength: 1000,
    value: item.body,
  };
  return (
    <div className="min-w-0 flex-1 space-y-2">
      {titleLabel && (
        <Input
          aria-label={t(titleLabel)}
          placeholder={t(titleLabel)}
          required={item.kind === "OBJECTION"}
          maxLength={200}
          value={item.title ?? ""}
          onChange={(e) => onChange({ title: e.target.value || null })}
        />
      )}
      {titleLabel ? (
        <Textarea rows={2} {...body} onChange={(e) => onChange({ body: e.target.value })} />
      ) : (
        <Input {...body} onChange={(e) => onChange({ body: e.target.value })} />
      )}
      {item.kind === "STEP" && (
        <div className="flex items-center gap-2">
          <Checkbox
            id={`required-${item.key}`}
            checked={item.required}
            onCheckedChange={(checked) => onChange({ required: checked === true })}
          />
          <Label htmlFor={`required-${item.key}`} className="text-xs">
            {t("playbook.requiredField")}
          </Label>
        </div>
      )}
      {item.kind === "OFFER" && (
        <div className="flex flex-wrap items-center gap-2 text-xs">
          <Label htmlFor={`start-${item.key}`}>{t("playbook.field.start")}</Label>
          <DateInput
            id={`start-${item.key}`}
            type="date"
            className="h-8 w-40"
            max={item.endsOn ?? undefined}
            value={item.startsOn ?? ""}
            onChange={(e) => onChange({ startsOn: e.target.value || null })}
          />
          <Label htmlFor={`end-${item.key}`}>{t("playbook.field.end")}</Label>
          <DateInput
            id={`end-${item.key}`}
            type="date"
            className="h-8 w-40"
            min={item.startsOn ?? undefined}
            value={item.endsOn ?? ""}
            onChange={(e) => onChange({ endsOn: e.target.value || null })}
          />
          {isExpired(item, localDay(new Date())) && (
            <Badge variant="destructive">{t("playbook.expired")}</Badge>
          )}
        </div>
      )}
    </div>
  );
}

/** "Pedir à IA" (acrescenta) e "Refazer com IA" (troca). Só chama a IA no clique. */
function StageAi({
  companyId,
  pipelineId,
  stageId,
  current,
  onDraft,
}: {
  companyId: string;
  pipelineId: string;
  stageId: string;
  current: string[];
  onDraft: (draft: { questions: string[]; steps: string[] }, replace: boolean) => void;
}) {
  const aiBlocked = usePipelineAiBlocked();
  const [asking, setAsking] = useState(false);
  const [instruction, setInstruction] = useState("");
  const run = useMutation({
    mutationFn: ({ replace }: { replace: boolean }) =>
      PlaybookService.aiDraft(companyId, pipelineId, {
        stageId,
        instruction: replace ? undefined : instruction.trim() || undefined,
        current: replace ? [] : current,
      }).then((draft) => ({ draft, replace })),
    onSuccess: ({ draft, replace }) => {
      onDraft(draft, replace);
      setAsking(false);
      setInstruction("");
      toast.success(t("playbook.ai.done"));
    },
    onError: () => toast.error(t("playbook.ai.error")),
  });
  return (
    <div className="space-y-2">
      <AiPipelineLimitNotice />
      <div className="flex flex-wrap gap-2">
        <Button
          type="button"
          variant="outline"
          size="sm"
          disabled={run.isPending || aiBlocked}
          onClick={() => setAsking((v) => !v)}
        >
          <Sparkles className="mr-2 h-3.5 w-3.5" />
          {t("playbook.ai.ask")}
        </Button>
        <Button
          type="button"
          variant="ghost"
          size="sm"
          disabled={run.isPending || aiBlocked}
          onClick={() => run.mutate({ replace: true })}
        >
          {t("playbook.ai.redo")}
        </Button>
      </div>
      {asking && (
        <div className="flex gap-2">
          <Input
            aria-label={t("playbook.ai.instruction")}
            placeholder={t("playbook.ai.placeholder")}
            maxLength={500}
            value={instruction}
            onChange={(e) => setInstruction(e.target.value)}
          />
          <Button
            type="button"
            size="sm"
            disabled={run.isPending || aiBlocked}
            onClick={() => run.mutate({ replace: false })}
          >
            {t("playbook.ai.generate")}
          </Button>
        </div>
      )}
      {run.isPending && <p className="text-xs text-muted-foreground">{t("playbook.ai.wait")}</p>}
    </div>
  );
}
