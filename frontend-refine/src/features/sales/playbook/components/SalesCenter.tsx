"use client";

import { useRef, useState, type ReactNode } from "react";
import { Plus, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { cn } from "@/lib/utils";
import { useSavePlaybook } from "../hooks/usePlaybook";
import type { Playbook, PlaybookItemKind } from "../types/playbook.types";
import {
  emptyItem,
  isExpired,
  localDay,
  toDraft,
  toPlaybook,
  type DraftItem,
} from "../utils/playbook";

type StageInfo = { id: string; name: string };
type Props = {
  companyId: string | null;
  pipelineId: string;
  stages: StageInfo[];
  playbook: Playbook;
  canEdit: boolean;
};

/** Seção aberta: uma etapa ou um dos assuntos que valem em qualquer etapa. */
type Selected = { stageId: string } | { kind: "OBJECTION" | "CASE" | "OFFER" };

const GENERAL: { kind: "OBJECTION" | "CASE" | "OFFER"; label: string }[] = [
  { kind: "OBJECTION", label: "Objeções" },
  { kind: "CASE", label: "Casos de sucesso" },
  { kind: "OFFER", label: "Ofertas" },
];

/** Tira o que ficou em branco: um campo vazio não vira item do roteiro. */
const filled = (items: DraftItem[]) =>
  items.filter((item) => item.body.trim() || (item.title ?? "").trim());

/** Roteiro de vendas do pipeline, no formato de frases do ClickMassa. Grava tudo de uma vez. */
export function SalesCenter({ companyId, pipelineId, stages, playbook, canEdit }: Props) {
  const [version, setVersion] = useState(playbook.version);
  const [saved, setSaved] = useState(() => toDraft(playbook));
  const [items, setItems] = useState(saved);
  const [changed, setChanged] = useState(false);
  const [selected, setSelected] = useState<Selected>(
    stages[0] ? { stageId: stages[0].id } : { kind: "OBJECTION" },
  );
  const nextKey = useRef(0);
  const save = useSavePlaybook(companyId, pipelineId);

  const edit = (next: DraftItem[]) => {
    setItems(next);
    setChanged(true);
  };
  const add = (kind: PlaybookItemKind, stageId: string | null) =>
    edit([...items, emptyItem(`new-${nextKey.current++}`, kind, stageId)]);
  const change = (key: string, patch: Partial<DraftItem>) =>
    edit(items.map((item) => (item.key === key ? { ...item, ...patch } : item)));
  const remove = (key: string) => edit(items.filter((item) => item.key !== key));
  const of = (kind: PlaybookItemKind, stageId: string | null) =>
    items.filter((item) => item.kind === kind && item.stageId === stageId);
  const countStage = (stageId: string) =>
    filled(items.filter((item) => item.stageId === stageId)).length;
  const countKind = (kind: PlaybookItemKind) => filled(of(kind, null)).length;

  const missing = [
    ...stages
      .filter((s) => countStage(s.id) === 0)
      .map((s) => ({ label: s.name, to: { stageId: s.id } })),
    ...GENERAL.filter((g) => countKind(g.kind) === 0).map((g) => ({
      label: g.label,
      to: { kind: g.kind } as Selected,
    })),
  ];

  const row = (item: DraftItem, content: ReactNode) => (
    <li key={item.key} className="flex items-start gap-2">
      <div className="min-w-0 flex-1">{content}</div>
      {canEdit && (
        <Button
          type="button"
          variant="ghost"
          size="icon"
          className="h-9 w-9 shrink-0 text-muted-foreground"
          aria-label="Apagar"
          onClick={() => remove(item.key)}
        >
          <Trash2 className="h-4 w-4" />
        </Button>
      )}
    </li>
  );
  const addButton = (label: string, kind: PlaybookItemKind, stageId: string | null) =>
    canEdit && (
      <button
        type="button"
        className="inline-flex items-center gap-1 text-sm font-medium text-primary hover:underline"
        onClick={() => add(kind, stageId)}
      >
        <Plus className="h-4 w-4" />
        {label}
      </button>
    );
  const field = (item: DraftItem, key: "title" | "body", placeholder: string, long = false) => {
    const value = (key === "title" ? item.title : item.body) ?? "";
    const props = {
      "aria-label": placeholder,
      placeholder,
      value,
      readOnly: !canEdit,
      maxLength: key === "title" ? 200 : 1000,
      onChange: (e: { target: { value: string } }) =>
        change(
          item.key,
          key === "title" ? { title: e.target.value || null } : { body: e.target.value },
        ),
    };
    return long ? <Textarea rows={2} {...props} /> : <Input {...props} />;
  };

  const stageIndex =
    "stageId" in selected ? stages.findIndex((s) => s.id === selected.stageId) : -1;
  const stage = stageIndex >= 0 ? stages[stageIndex] : null;
  const nextStage = stageIndex >= 0 ? stages[stageIndex + 1] : undefined;
  const today = localDay(new Date());

  let content: ReactNode;
  if (stage) {
    content = (
      <div className="space-y-8">
        <h2 className="text-lg font-semibold">Na etapa {stage.name}</h2>
        <section className="space-y-3" aria-label="Perguntas">
          <p className="text-sm font-medium">O vendedor pergunta:</p>
          <ul className="space-y-2">
            {of("QUESTION", stage.id).map((item) =>
              row(item, field(item, "body", "Ex.: Como nos conheceu?")),
            )}
          </ul>
          {addButton("outra pergunta", "QUESTION", stage.id)}
        </section>
        <section className="space-y-3" aria-label="Passos">
          <p className="text-sm font-medium">
            {nextStage
              ? `Antes de mover o negócio para ${nextStage.name}, ele precisa:`
              : "Antes de ganhar o negócio, ele precisa:"}
          </p>
          <ul className="space-y-2">
            {of("STEP", stage.id).map((item) =>
              row(
                item,
                <div className="space-y-1">
                  {field(item, "body", "Ex.: confirmar o telefone do cliente")}
                  <label className="flex items-center gap-2 text-xs text-muted-foreground">
                    <Checkbox
                      checked={item.required}
                      disabled={!canEdit}
                      onCheckedChange={(v) => change(item.key, { required: v === true })}
                    />
                    Obrigatório para mover
                  </label>
                </div>,
              ),
            )}
          </ul>
          {addButton("passo", "STEP", stage.id)}
        </section>
      </div>
    );
  } else if ("kind" in selected && selected.kind === "OBJECTION") {
    content = (
      <section className="space-y-4" aria-label="Objeções">
        <h2 className="text-lg font-semibold">Objeções</h2>
        <ul className="space-y-4">
          {of("OBJECTION", null).map((item) =>
            row(
              item,
              <div className="space-y-2 rounded-lg border p-3">
                <p className="text-sm">Quando o cliente diz</p>
                {field(item, "title", "Ex.: está caro")}
                <p className="text-sm">o vendedor responde</p>
                {field(item, "body", "Ex.: dá para parcelar em 10x sem juros", true)}
              </div>,
            ),
          )}
        </ul>
        {addButton("outra objeção", "OBJECTION", null)}
      </section>
    );
  } else if ("kind" in selected && selected.kind === "CASE") {
    content = (
      <section className="space-y-4" aria-label="Casos de sucesso">
        <h2 className="text-lg font-semibold">Casos de sucesso</h2>
        <ul className="space-y-4">
          {of("CASE", null).map((item) =>
            row(
              item,
              <div className="space-y-2 rounded-lg border p-3">
                <p className="text-sm">Conte o caso da</p>
                {field(item, "title", "cliente")}
                {field(item, "body", "o problema que tinha e o resultado", true)}
              </div>,
            ),
          )}
        </ul>
        {addButton("outro caso", "CASE", null)}
      </section>
    );
  } else {
    content = (
      <section className="space-y-4" aria-label="Ofertas">
        <h2 className="text-lg font-semibold">Ofertas</h2>
        <p className="text-sm text-muted-foreground">
          O assistente só cita a oferta dentro das datas.
        </p>
        <ul className="space-y-4">
          {of("OFFER", null).map((item) =>
            row(
              item,
              <div className="space-y-2 rounded-lg border p-3">
                <div className="flex flex-wrap items-center gap-2 text-sm">
                  De
                  <Input
                    type="date"
                    aria-label="Quando começa"
                    className="h-9 w-40"
                    readOnly={!canEdit}
                    max={item.endsOn ?? undefined}
                    value={item.startsOn ?? ""}
                    onChange={(e) => change(item.key, { startsOn: e.target.value || null })}
                  />
                  a
                  <Input
                    type="date"
                    aria-label="Quando acaba"
                    className="h-9 w-40"
                    readOnly={!canEdit}
                    min={item.startsOn ?? undefined}
                    value={item.endsOn ?? ""}
                    onChange={(e) => change(item.key, { endsOn: e.target.value || null })}
                  />
                  , ofereça
                  {isExpired(item, today) && (
                    <span className="rounded bg-destructive/10 px-2 py-0.5 text-xs text-destructive">
                      Vencida
                    </span>
                  )}
                </div>
                {field(item, "body", "a oferta", true)}
              </div>,
            ),
          )}
        </ul>
        {addButton("outra oferta", "OFFER", null)}
      </section>
    );
  }

  const navButton = (active: boolean, label: string, count: number, onClick: () => void) => (
    <button
      type="button"
      onClick={onClick}
      aria-current={active ? "true" : undefined}
      className={cn(
        "flex w-full items-center justify-between gap-2 rounded-md px-3 py-2 text-left text-sm",
        active ? "bg-primary/10 font-medium text-primary" : "hover:bg-muted",
      )}
    >
      <span className="truncate">{label}</span>
      {count > 0 ? (
        <span className="text-xs text-muted-foreground">{count}</span>
      ) : (
        <span className="shrink-0 rounded bg-amber-100 px-1.5 py-0.5 text-[11px] text-amber-800">
          Nada escrito
        </span>
      )}
    </button>
  );

  return (
    <form
      onSubmit={(e) => {
        e.preventDefault();
        const kept = filled(items);
        save.mutate(toPlaybook(version, kept), {
          onSuccess: (result) => {
            const draft = toDraft(result);
            setVersion(result.version);
            setSaved(draft);
            setItems(draft);
            setChanged(false);
          },
        });
      }}
    >
      <fieldset disabled={save.isPending} className="grid gap-6 lg:grid-cols-[16rem_1fr_18rem]">
        <nav aria-label="Seções do roteiro" className="space-y-4">
          <div className="space-y-1">
            <p className="px-3 text-xs font-semibold uppercase text-muted-foreground">Etapas</p>
            {stages.map((s) =>
              navButton(
                "stageId" in selected && selected.stageId === s.id,
                s.name,
                countStage(s.id),
                () => setSelected({ stageId: s.id }),
              ),
            )}
          </div>
          <div className="space-y-1">
            <p className="px-3 text-xs font-semibold uppercase text-muted-foreground">
              Em qualquer etapa
            </p>
            {GENERAL.map((g) =>
              navButton(
                "kind" in selected && selected.kind === g.kind,
                g.label,
                countKind(g.kind),
                () => setSelected({ kind: g.kind }),
              ),
            )}
          </div>
        </nav>

        <div className="min-w-0 rounded-xl border bg-card p-5">{content}</div>

        <aside className="space-y-3">
          <div className="rounded-xl border bg-card p-4">
            <p className="text-sm font-semibold">O que falta</p>
            {missing.length === 0 ? (
              <p className="mt-2 text-sm text-muted-foreground">O roteiro está completo.</p>
            ) : (
              <ul className="mt-2 space-y-2">
                {missing.map((m) => (
                  <li key={m.label} className="flex items-center justify-between gap-2 text-sm">
                    <span className="truncate">{m.label}</span>
                    <button
                      type="button"
                      className="text-xs font-medium text-primary hover:underline"
                      onClick={() => setSelected(m.to)}
                    >
                      Escrever
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </aside>
      </fieldset>

      {canEdit && changed && (
        <div className="sticky bottom-0 z-10 mt-4 flex items-center justify-end gap-3 border-t bg-background py-3 pr-20">
          <span className="mr-auto text-sm text-muted-foreground">Alterações não salvas</span>
          <Button
            type="button"
            variant="outline"
            disabled={save.isPending}
            onClick={() => {
              setItems(saved);
              setChanged(false);
            }}
          >
            Cancelar
          </Button>
          <Button type="submit" disabled={save.isPending}>
            Salvar alterações
          </Button>
        </div>
      )}
    </form>
  );
}
