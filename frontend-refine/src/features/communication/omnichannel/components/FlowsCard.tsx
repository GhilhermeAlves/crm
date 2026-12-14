"use client";

import { useState, type FormEvent } from "react";
import { ArrowDown, ArrowUp, Pencil, Plus, Trash2, Workflow, X } from "lucide-react";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { useChangeFlow, useFlows } from "../hooks/useFlows";
import { useInboxAgents, useQueues } from "../hooks/useOmnichannel";
import type { Flow, FlowStep, FlowStepType } from "../types/flow.types";
import { useConnections } from "@/features/connections/hooks/useIntegrations";

export const STEP_LABELS: Record<FlowStepType, string> = {
  MESSAGE: "Enviar mensagem",
  WAIT: "Esperar",
  QUEUE: "Mudar de setor",
  ASSIGN: "Atribuir a alguém",
  RETURN_TO_AI: "Devolver ao Léo",
  RESOLVE: "Finalizar conversa",
  HTTP_REQUEST: "Consultar sistema",
};

const UNITS = { minutes: 1, hours: 60, days: 1440 } as const;
type Unit = keyof typeof UNITS;

type Draft = { id?: string; name: string; stopOnReply: boolean; steps: FlowStep[] };

/** Espera em minutos mostrada na maior unidade exata. */
export function waitLabel(minutes: number): string {
  if (minutes % 1440 === 0) return `${minutes / 1440} dia(s)`;
  if (minutes % 60 === 0) return `${minutes / 60} hora(s)`;
  return `${minutes} min`;
}

function unitOf(minutes: number): Unit {
  return minutes % 1440 === 0 ? "days" : minutes % 60 === 0 ? "hours" : "minutes";
}

const SELECT =
  "h-9 w-full rounded-md border border-input bg-background px-2 text-sm disabled:opacity-70";

/** Passo "Consultar sistema": a conexão e o nome da variável da resposta. */
function HttpStepEditor({
  step,
  index,
  onChange,
}: {
  step: FlowStep;
  index: number;
  onChange: (step: FlowStep) => void;
}) {
  const { data: connections = [] } = useConnections();
  return (
    <div className="space-y-2">
      <select
        aria-label={`Conexão do passo ${index + 1}`}
        className={SELECT}
        value={step.connectionId ?? ""}
        onChange={(e) => onChange({ ...step, connectionId: e.target.value || null })}
      >
        <option value="">Escolha a conexão…</option>
        {connections.map((c) => (
          <option key={c.id} value={c.id}>
            {c.name}
          </option>
        ))}
      </select>
      <Input
        aria-label={`Variável da resposta do passo ${index + 1}`}
        placeholder="resposta"
        maxLength={40}
        value={step.saveAs ?? ""}
        onChange={(e) => onChange({ ...step, saveAs: e.target.value })}
      />
      <p className="text-xs text-muted-foreground">
        Use nas próximas mensagens: {"{{variavel."}
        {step.saveAs?.trim() || "resposta"}
        {".campo}}"}
      </p>
    </div>
  );
}

function StepEditor({
  step,
  index,
  onChange,
}: {
  step: FlowStep;
  index: number;
  onChange: (step: FlowStep) => void;
}) {
  const { data: queues = [] } = useQueues();
  const { data: agents = [] } = useInboxAgents(step.type === "ASSIGN");
  const id = `flow-step-${index}`;
  switch (step.type) {
    case "MESSAGE":
      return (
        <Textarea
          aria-label={`Mensagem do passo ${index + 1}`}
          value={step.text ?? ""}
          maxLength={4000}
          rows={3}
          placeholder="Olá! Passando para saber se ficou alguma dúvida."
          onChange={(e) => onChange({ ...step, text: e.target.value })}
        />
      );
    case "WAIT": {
      const minutes = step.minutes ?? 60;
      const unit = unitOf(minutes);
      return (
        <div className="flex gap-2">
          <Input
            aria-label={`Tempo de espera do passo ${index + 1}`}
            type="number"
            min={1}
            className="w-24"
            value={minutes / UNITS[unit]}
            onChange={(e) =>
              onChange({ ...step, minutes: Math.max(1, Number(e.target.value) || 1) * UNITS[unit] })
            }
          />
          <select
            aria-label={`Unidade da espera do passo ${index + 1}`}
            className={SELECT}
            value={unit}
            onChange={(e) =>
              onChange({
                ...step,
                minutes: (minutes / UNITS[unit]) * UNITS[e.target.value as Unit],
              })
            }
          >
            <option value="minutes">minutos</option>
            <option value="hours">horas</option>
            <option value="days">dias</option>
          </select>
        </div>
      );
    }
    case "QUEUE":
      return (
        <select
          id={id}
          aria-label={`Setor do passo ${index + 1}`}
          className={SELECT}
          value={step.queueId ?? ""}
          onChange={(e) => onChange({ ...step, queueId: e.target.value || null })}
        >
          <option value="">Geral</option>
          {queues.map((q) => (
            <option key={q.id} value={q.id}>
              {q.name}
            </option>
          ))}
        </select>
      );
    case "ASSIGN":
      return (
        <select
          id={id}
          aria-label={`Responsável do passo ${index + 1}`}
          className={SELECT}
          value={step.userId ?? ""}
          onChange={(e) => onChange({ ...step, userId: e.target.value || null })}
        >
          <option value="">Escolha…</option>
          {agents.map((a) => (
            <option key={a.id} value={a.id}>
              {a.name}
            </option>
          ))}
        </select>
      );
    case "HTTP_REQUEST":
      return <HttpStepEditor step={step} index={index} onChange={onChange} />;
    default:
      return null;
  }
}

/** Motivo para não salvar ainda, ou null. */
export function draftProblem(draft: Draft): string | null {
  if (!draft.name.trim()) return "Dê um nome ao fluxo.";
  if (draft.steps.length === 0) return "Adicione pelo menos um passo.";
  const i = draft.steps.findIndex(
    (s) =>
      (s.type === "MESSAGE" && !s.text?.trim()) ||
      (s.type === "ASSIGN" && !s.userId) ||
      (s.type === "HTTP_REQUEST" && !s.connectionId),
  );
  return i < 0 ? null : `Complete o passo ${i + 1}.`;
}

/** Fluxos de conversa: passos em ordem que o atendente dispara dentro da conversa. */
export function FlowsCard({ canEdit }: { canEdit: boolean }) {
  const { data: flows = [], isLoading, isError } = useFlows();
  const change = useChangeFlow();
  const [draft, setDraft] = useState<Draft | null>(null);
  const [toDelete, setToDelete] = useState<Flow | null>(null);

  const setStep = (i: number, step: FlowStep) =>
    draft && setDraft({ ...draft, steps: draft.steps.map((s, k) => (k === i ? step : s)) });
  const move = (i: number, by: number) => {
    if (!draft) return;
    const steps = [...draft.steps];
    [steps[i], steps[i + by]] = [steps[i + by], steps[i]];
    setDraft({ ...draft, steps });
  };
  const problem = draft ? draftProblem(draft) : null;

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!draft || problem) return;
    change.mutate(
      {
        type: "save",
        id: draft.id,
        request: { name: draft.name.trim(), stopOnReply: draft.stopOnReply, steps: draft.steps },
      },
      { onSuccess: () => setDraft(null) },
    );
  };

  return (
    <Card>
      <CardHeader className="flex flex-row items-start justify-between gap-2 space-y-0">
        <div className="space-y-1.5">
          <CardTitle className="flex items-center gap-2 text-base">
            <Workflow className="h-4 w-4" />
            Fluxos
          </CardTitle>
          <p className="text-sm text-muted-foreground">
            Sequências de mensagens, esperas e ações que o atendente inicia pela conversa.
          </p>
        </div>
        {canEdit && (
          <Button
            size="sm"
            onClick={() =>
              setDraft({ name: "", stopOnReply: true, steps: [{ type: "MESSAGE", text: "" }] })
            }
          >
            <Plus className="h-4 w-4" />
            Novo fluxo
          </Button>
        )}
      </CardHeader>
      <CardContent>
        {isLoading || isError || flows.length === 0 ? (
          <p className="text-sm text-muted-foreground">
            {isLoading
              ? "Carregando…"
              : isError
                ? "Não foi possível carregar os fluxos."
                : "Nenhum fluxo ainda."}
          </p>
        ) : (
          <ul className="divide-y rounded-md border">
            {flows.map((f) => (
              <li key={f.id} className="flex items-center justify-between gap-2 px-3 py-2">
                <div className="min-w-0 text-sm">
                  <p className="font-medium">{f.name}</p>
                  <p className="truncate text-muted-foreground">
                    {f.steps
                      .map((s) =>
                        s.type === "WAIT"
                          ? `Esperar ${waitLabel(s.minutes ?? 0)}`
                          : STEP_LABELS[s.type],
                      )
                      .join(" → ")}
                  </p>
                </div>
                {canEdit && (
                  <div className="flex shrink-0 gap-1">
                    <Button
                      variant="ghost"
                      size="icon"
                      className="h-8 w-8"
                      aria-label={`Editar ${f.name}`}
                      onClick={() => setDraft(f)}
                    >
                      <Pencil className="h-4 w-4" />
                    </Button>
                    <Button
                      variant="ghost"
                      size="icon"
                      className="h-8 w-8 hover:text-destructive"
                      aria-label={`Remover ${f.name}`}
                      onClick={() => setToDelete(f)}
                    >
                      <Trash2 className="h-4 w-4" />
                    </Button>
                  </div>
                )}
              </li>
            ))}
          </ul>
        )}
      </CardContent>

      <Dialog open={draft !== null} onOpenChange={(open) => !open && setDraft(null)}>
        <DialogContent className="max-h-[90dvh] overflow-y-auto sm:max-w-[560px]">
          <DialogHeader>
            <DialogTitle>{draft?.id ? "Editar fluxo" : "Novo fluxo"}</DialogTitle>
          </DialogHeader>
          {draft && (
            <form onSubmit={handleSubmit} className="space-y-4">
              <div className="space-y-1.5">
                <Label htmlFor="flow-name">Nome</Label>
                <Input
                  id="flow-name"
                  value={draft.name}
                  maxLength={120}
                  placeholder="Ex.: Retorno de orçamento"
                  onChange={(e) => setDraft({ ...draft, name: e.target.value })}
                />
              </div>
              <label className="flex items-start gap-2 text-sm">
                <input
                  type="checkbox"
                  className="mt-0.5"
                  checked={draft.stopOnReply}
                  onChange={(e) => setDraft({ ...draft, stopOnReply: e.target.checked })}
                />
                <span>
                  Parar se o cliente responder
                  <span className="block text-xs text-muted-foreground">
                    Evita mandar a próxima mensagem quando a conversa já voltou.
                  </span>
                </span>
              </label>
              <ol className="space-y-3">
                {draft.steps.map((step, i) => (
                  <li key={i} className="space-y-2 rounded-lg border p-3">
                    <div className="flex items-center gap-2">
                      <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-primary/10 text-xs font-semibold text-primary">
                        {i + 1}
                      </span>
                      <select
                        aria-label={`Tipo do passo ${i + 1}`}
                        className={SELECT}
                        value={step.type}
                        onChange={(e) => {
                          const type = e.target.value as FlowStepType;
                          setStep(i, type === "WAIT" ? { type, minutes: 60 } : { type });
                        }}
                      >
                        {(Object.keys(STEP_LABELS) as FlowStepType[]).map((type) => (
                          <option key={type} value={type}>
                            {STEP_LABELS[type]}
                          </option>
                        ))}
                      </select>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon"
                        className="h-8 w-8 shrink-0"
                        aria-label={`Subir passo ${i + 1}`}
                        disabled={i === 0}
                        onClick={() => move(i, -1)}
                      >
                        <ArrowUp className="h-4 w-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon"
                        className="h-8 w-8 shrink-0"
                        aria-label={`Descer passo ${i + 1}`}
                        disabled={i === draft.steps.length - 1}
                        onClick={() => move(i, 1)}
                      >
                        <ArrowDown className="h-4 w-4" />
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon"
                        className="h-8 w-8 shrink-0 hover:text-destructive"
                        aria-label={`Remover passo ${i + 1}`}
                        onClick={() =>
                          setDraft({ ...draft, steps: draft.steps.filter((_, k) => k !== i) })
                        }
                      >
                        <X className="h-4 w-4" />
                      </Button>
                    </div>
                    <StepEditor step={step} index={i} onChange={(s) => setStep(i, s)} />
                  </li>
                ))}
              </ol>
              {draft.steps.length < 20 && (
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() =>
                    setDraft({ ...draft, steps: [...draft.steps, { type: "MESSAGE", text: "" }] })
                  }
                >
                  <Plus className="h-4 w-4" />
                  Adicionar passo
                </Button>
              )}
              {problem && <p className="text-xs text-muted-foreground">{problem}</p>}
              <div className="flex justify-end gap-2">
                <Button type="button" variant="outline" onClick={() => setDraft(null)}>
                  Cancelar
                </Button>
                <Button type="submit" disabled={!!problem || change.isPending}>
                  Salvar
                </Button>
              </div>
            </form>
          )}
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={toDelete !== null}
        onOpenChange={(open) => !open && setToDelete(null)}
        title="Remover fluxo?"
        description={`"${toDelete?.name ?? ""}" deixa de aparecer nas conversas. Quem já está rodando termina normalmente.`}
        confirmLabel="Remover"
        variant="destructive"
        onConfirm={() =>
          toDelete &&
          change.mutate({ type: "delete", id: toDelete.id }, { onSuccess: () => setToDelete(null) })
        }
      />
    </Card>
  );
}
