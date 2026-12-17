"use client";

import { useRef, useState, type ReactNode } from "react";
import { CheckCircle2, Plus, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { DateInput } from "@/components/ui/date-input";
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

type StageInfo = { id: string; name: string; color?: string | null };
type Props = {
  companyId: string | null;
  pipelineId: string;
  stages: StageInfo[];
  pipelineName: string;
  playbook: Playbook;
  canEdit: boolean;
};

type General = "OBJECTION" | "CASE" | "OFFER";

const GENERAL: {
  kind: General;
  nav: string;
  title: string;
  one: string;
  many: string;
  none: string;
}[] = [
  {
    kind: "OBJECTION",
    nav: "Objeções",
    title: "Quando o cliente diz",
    one: "objeção",
    many: "objeções",
    none: "Nenhuma objeção",
  },
  {
    kind: "CASE",
    nav: "Casos de sucesso",
    title: "Para mostrar que funciona",
    one: "caso",
    many: "casos",
    none: "Nenhum caso",
  },
  {
    kind: "OFFER",
    nav: "Ofertas",
    title: "Ofertas valendo",
    one: "oferta",
    many: "ofertas",
    none: "Nenhuma oferta",
  },
];

const plural = (n: number, one: string, many: string) => `${n} ${n === 1 ? one : many}`;

/** Tira o que ficou em branco: um campo vazio não vira item do roteiro. */
const filled = (items: DraftItem[]) =>
  items.filter((item) => item.body.trim() || (item.title ?? "").trim());

const sectionId = (key: string) => `roteiro-${key}`;
const scrollTo = (key: string) =>
  document.getElementById(sectionId(key))?.scrollIntoView?.({ behavior: "smooth", block: "start" });

/**
 * Roteiro de vendas do pipeline, como no ClickMassa: uma página corrida com todas as etapas e,
 * no fim, o que vale em qualquer etapa. O menu da esquerda só rola até cada parte. Grava tudo de uma vez.
 */
export function SalesCenter({
  companyId,
  pipelineId,
  stages,
  pipelineName,
  playbook,
  canEdit,
}: Props) {
  const [version, setVersion] = useState(playbook.version);
  const [saved, setSaved] = useState(() => toDraft(playbook));
  const [items, setItems] = useState(saved);
  const [changed, setChanged] = useState(false);
  const nextKey = useRef(0);
  const save = useSavePlaybook(companyId, pipelineId);
  const today = localDay(new Date());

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
  const count = (kind: PlaybookItemKind, stageId: string | null) =>
    filled(of(kind, stageId)).length;

  const stageSummary = (id: string) => {
    const q = count("QUESTION", id);
    const s = count("STEP", id);
    if (q + s === 0) return null;
    return `${plural(q, "pergunta", "perguntas")}, ${plural(s, "passo", "passos")}`;
  };

  /** "Escrever" do que falta: abre um campo novo na parte e rola até ela. */
  const write = (kind: PlaybookItemKind, stageId: string | null, anchor: string) => {
    if (canEdit) add(kind, stageId);
    setTimeout(() => scrollTo(anchor), 0);
  };

  const missing = [
    ...stages.flatMap((s) => [
      ...(count("STEP", s.id) === 0
        ? [
            {
              key: `${s.id}-s`,
              label: s.name,
              hint: "Nenhum passo antes de mover",
              kind: "STEP" as const,
              stageId: s.id,
            },
          ]
        : []),
      ...(count("QUESTION", s.id) === 0
        ? [
            {
              key: `${s.id}-q`,
              label: s.name,
              hint: "Nenhuma pergunta",
              kind: "QUESTION" as const,
              stageId: s.id,
            },
          ]
        : []),
    ]),
    ...GENERAL.filter((g) => count(g.kind, null) === 0).map((g) => ({
      key: g.kind,
      label: g.nav,
      hint: g.none,
      kind: g.kind,
      stageId: null,
    })),
  ];

  const trash = (item: DraftItem) =>
    canEdit && (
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
    );
  /** Link azul: "+ outra pergunta" quando já tem, "escreva a primeira pergunta" quando não. */
  const addLink = (label: string, kind: PlaybookItemKind, stageId: string | null) =>
    canEdit && (
      <button
        type="button"
        className="inline-flex items-center gap-1 text-sm font-medium text-primary hover:underline"
        onClick={() => add(kind, stageId)}
      >
        <Plus className="h-3.5 w-3.5" />
        {label}
      </button>
    );
  const field = (item: DraftItem, key: "title" | "body", placeholder: string, long = false) => {
    const props = {
      "aria-label": placeholder,
      placeholder,
      value: (key === "title" ? item.title : item.body) ?? "",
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

  const row = (anchor: string, left: ReactNode, right: ReactNode) => (
    <section
      key={anchor}
      id={sectionId(anchor)}
      className="grid scroll-mt-4 gap-4 border-t px-5 py-5 md:grid-cols-[12rem_1fr]"
    >
      <div>{left}</div>
      <div className="min-w-0 space-y-3 text-sm">{right}</div>
    </section>
  );

  const stageRows = stages.map((stage, index) => {
    const next = stages[index + 1];
    const questions = of("QUESTION", stage.id);
    const steps = of("STEP", stage.id);
    return row(
      stage.id,
      <>
        <p className="flex items-center gap-2 font-semibold">
          <span
            className="h-2 w-2 shrink-0 rounded-full bg-primary"
            style={stage.color ? { backgroundColor: stage.color } : undefined}
          />
          Na etapa {stage.name}
        </p>
        <p className="pl-4 text-xs text-muted-foreground">
          {stageSummary(stage.id) ?? "Nenhuma pergunta, nenhum passo"}
        </p>
      </>,
      <>
        <div className="space-y-2" aria-label={`Perguntas da etapa ${stage.name}`}>
          <p>O vendedor pergunta:</p>
          {questions.map((item) => (
            <div key={item.key} className="flex items-start gap-2">
              {field(item, "body", "Ex.: Como nos conheceu?")}
              {trash(item)}
            </div>
          ))}
          {addLink(
            questions.length ? "outra pergunta" : "escreva a primeira pergunta",
            "QUESTION",
            stage.id,
          )}
        </div>
        <div className="space-y-2" aria-label={`Passos da etapa ${stage.name}`}>
          <p>
            {next
              ? `Antes de mover o negócio para ${next.name}, ele precisa:`
              : "Antes de ganhar o negócio, ele precisa:"}
          </p>
          {steps.map((item) => (
            <div key={item.key} className="flex items-start gap-2">
              <div className="min-w-0 flex-1 space-y-1">
                {field(item, "body", "Ex.: confirmar o telefone do cliente")}
                <label className="flex items-center gap-2 text-xs text-muted-foreground">
                  <Checkbox
                    checked={item.required}
                    disabled={!canEdit}
                    onCheckedChange={(v) => change(item.key, { required: v === true })}
                  />
                  Obrigatório para mover
                </label>
              </div>
              {trash(item)}
            </div>
          ))}
          {addLink(steps.length ? "passo" : "escrever o primeiro passo", "STEP", stage.id)}
        </div>
      </>,
    );
  });

  const generalRow = (g: (typeof GENERAL)[number]) => {
    const list = of(g.kind, null);
    const n = count(g.kind, null);
    const left = (
      <>
        <p className="font-semibold">{g.title}</p>
        <p className="text-xs text-muted-foreground">{n ? plural(n, g.one, g.many) : g.none}</p>
      </>
    );
    let body: ReactNode;
    if (g.kind === "OBJECTION") {
      body = list.map((item) => (
        <div key={item.key} className="flex items-start gap-2">
          <div className="min-w-0 flex-1 space-y-1">
            {field(item, "title", "Ex.: está caro")}
            <p className="text-muted-foreground">o vendedor responde:</p>
            {field(item, "body", "Ex.: dá para parcelar em 10x sem juros", true)}
          </div>
          {trash(item)}
        </div>
      ));
    } else if (g.kind === "CASE") {
      body = list.map((item) => (
        <div key={item.key} className="flex items-start gap-2">
          <div className="min-w-0 flex-1 space-y-1">
            <p>Conte o caso da</p>
            {field(item, "title", "Ex.: Clínica Sorriso, Campinas")}
            {field(item, "body", "o problema que tinha e o resultado", true)}
          </div>
          {trash(item)}
        </div>
      ));
    } else {
      body = list.map((item) => (
        <div key={item.key} className="flex items-start gap-2">
          <div className="min-w-0 flex-1 space-y-1">
            <div className="flex flex-wrap items-center gap-2">
              De
              <DateInput
                type="date"
                aria-label="Quando começa"
                className="h-9 w-40"
                readOnly={!canEdit}
                max={item.endsOn ?? undefined}
                value={item.startsOn ?? ""}
                onChange={(e) => change(item.key, { startsOn: e.target.value || null })}
              />
              a
              <DateInput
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
          </div>
          {trash(item)}
        </div>
      ));
    }
    const first = {
      OBJECTION: "escreva a primeira objeção",
      CASE: "escreva o primeiro caso",
      OFFER: "escreva a primeira oferta",
    }[g.kind];
    const other = { OBJECTION: "outra objeção", CASE: "outro caso", OFFER: "outra oferta" }[g.kind];
    const hint = {
      OBJECTION: null,
      CASE: "Clientes que você já ajudou: o problema que tinham e o resultado. O assistente cita na sugestão de resposta.",
      OFFER:
        "Promoções e condições com data para acabar. O assistente só cita a oferta dentro do período. Não é o envio em massa: esse fica em Campanhas.",
    }[g.kind];
    return row(
      g.kind,
      left,
      <>
        {g.kind === "OBJECTION" && list.length > 0 && <p>Quando o cliente diz:</p>}
        {body}
        {addLink(list.length ? other : first, g.kind, null)}
        {hint && <p className="text-xs text-muted-foreground">{hint}</p>}
      </>,
    );
  };

  const navItem = (anchor: string, label: string, summary: string | null) => (
    <button
      key={anchor}
      type="button"
      onClick={() => scrollTo(anchor)}
      className="block w-full rounded-md px-3 py-1.5 text-left hover:bg-muted"
    >
      <span className="block truncate text-sm">{label}</span>
      {summary ? (
        <span className="block text-xs text-muted-foreground">{summary}</span>
      ) : (
        <span className="block text-xs text-amber-600">Nada escrito</span>
      )}
    </button>
  );

  return (
    <form
      onSubmit={(e) => {
        e.preventDefault();
        save.mutate(toPlaybook(version, filled(items)), {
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
      <fieldset disabled={save.isPending} className="grid gap-6 lg:grid-cols-[13rem_1fr_19rem]">
        <nav aria-label="Seções do roteiro" className="space-y-4 lg:sticky lg:top-4 lg:self-start">
          <div className="space-y-0.5">
            <p className="px-3 pb-1 text-xs font-semibold text-muted-foreground">Etapas</p>
            {stages.map((s) => navItem(s.id, s.name, stageSummary(s.id)))}
          </div>
          <div className="space-y-0.5">
            <p className="px-3 pb-1 text-xs font-semibold text-muted-foreground">
              Em qualquer etapa
            </p>
            {GENERAL.map((g) => {
              const n = count(g.kind, null);
              return navItem(g.kind, g.nav, n ? plural(n, g.one, g.many) : null);
            })}
          </div>
        </nav>

        <div className="min-w-0 overflow-hidden rounded-xl border bg-card">
          <p className="px-5 py-5 text-sm">
            O pipeline <b>{pipelineName}</b> tem <b>{plural(stages.length, "etapa", "etapas")}</b>.
            O assistente lê este roteiro e lembra o vendedor do que fazer em cada conversa.
          </p>
          {stageRows}
          <p className="border-t bg-muted/30 px-5 py-2 text-xs font-medium text-muted-foreground">
            Em qualquer etapa
          </p>
          {GENERAL.map(generalRow)}
        </div>

        <aside className="space-y-4 lg:sticky lg:top-4 lg:self-start">
          <div className="rounded-xl border bg-card p-4">
            <p className="text-sm font-semibold">
              Esperando você <span className="text-amber-600">0</span>
            </p>
            <p className="text-xs text-muted-foreground">Nada entra no roteiro sem você aprovar.</p>
            <p className="mt-3 flex items-center gap-1.5 text-sm text-emerald-600">
              <CheckCircle2 className="h-4 w-4" />
              Nada esperando você.
            </p>
          </div>
          <div className="rounded-xl border bg-card p-4">
            <p className="text-sm font-semibold">O que falta</p>
            <p className="text-xs text-muted-foreground">
              O assistente só lembra o vendedor do que está escrito.
            </p>
            {missing.length === 0 ? (
              <p className="mt-3 text-sm text-muted-foreground">O roteiro está completo.</p>
            ) : (
              <ul className="mt-2 max-h-[60vh] divide-y overflow-y-auto">
                {missing.map((m) => (
                  <li key={m.key} className="flex items-center justify-between gap-2 py-2">
                    <span className="min-w-0">
                      <span className="block truncate text-sm">{m.label}</span>
                      <span className="block text-xs text-muted-foreground">{m.hint}</span>
                    </span>
                    {canEdit && (
                      <button
                        type="button"
                        className="text-sm font-medium text-primary hover:underline"
                        onClick={() => write(m.kind, m.stageId, m.stageId ?? m.kind)}
                      >
                        Escrever
                      </button>
                    )}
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
