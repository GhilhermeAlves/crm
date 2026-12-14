"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { Label } from "@/components/ui/label";
import { Skeleton } from "@/components/ui/skeleton";
import { Switch } from "@/components/ui/switch";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { usePipeline } from "../hooks/usePipelines";
import {
  usePipelineAutomation,
  useSavePipelineAutomation,
  type PipelineAutomation,
} from "../hooks/usePipelineAutomation";

const NONE = "__none__";

type Props = { companyId: string; pipelineId: string };

/** Aba "Automático" do Configurar funil: o funil só se move sozinho com isto ligado. */
export function AutomationRuleForm({ companyId, pipelineId }: Props) {
  const rule = usePipelineAutomation(companyId, pipelineId);
  const pipeline = usePipeline(companyId, pipelineId);
  if (rule.isLoading || pipeline.isLoading || !rule.data) {
    return <Skeleton className="h-64 w-full" />;
  }
  const stages = [...(pipeline.data?.stages ?? [])].sort((a, b) => a.order - b.order);
  return (
    <RuleEditor
      companyId={companyId}
      pipelineId={pipelineId}
      initial={rule.data}
      stages={stages.map((s) => ({ id: s.id, name: s.name }))}
    />
  );
}

function RuleEditor({
  companyId,
  pipelineId,
  initial,
  stages,
}: Props & { initial: PipelineAutomation; stages: { id: string; name: string }[] }) {
  const [form, setForm] = useState<PipelineAutomation>(initial);
  const save = useSavePipelineAutomation(companyId, pipelineId);
  const set = (change: Partial<PipelineAutomation>) => setForm({ ...form, ...change });

  const stageSelect = (
    label: string,
    hint: string,
    value: string | null,
    onChange: (v: string | null) => void,
    disabled = false,
  ) => (
    <div className="space-y-1">
      <Label>{label}</Label>
      <Select
        value={value ?? NONE}
        onValueChange={(v) => onChange(v === NONE ? null : v)}
        disabled={!form.enabled || disabled}
      >
        <SelectTrigger aria-label={label}>
          <SelectValue />
        </SelectTrigger>
        <SelectContent>
          <SelectItem value={NONE}>Não mover</SelectItem>
          {stages.map((s) => (
            <SelectItem key={s.id} value={s.id}>
              {s.name}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
      <p className="text-xs text-muted-foreground">{hint}</p>
    </div>
  );

  return (
    <div className="space-y-5">
      <div className="flex items-start justify-between gap-4 rounded-md border p-3">
        <div>
          <p className="text-sm font-medium">
            Movimentação automática por módulos (Agenda, Orçamento e Financeiro)
          </p>
          <p className="text-xs text-muted-foreground">
            {form.enabled
              ? "Ligado: a agenda, o orçamento e o financeiro movem o negócio aberto do paciente. Agenda e orçamento só avançam o negócio, nunca voltam; cada acontecimento age uma vez só."
              : "Modo manual ativo: você move os cards livremente sem dependência de agenda, orçamento ou financeiro."}
          </p>
        </div>
        <Switch
          checked={form.enabled}
          onCheckedChange={(enabled) => set({ enabled })}
          aria-label="Movimentação automática por módulos (Agenda, Orçamento e Financeiro)"
        />
      </div>

      <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
        {stageSelect(
          "Consulta agendada",
          "Ao criar um agendamento para o paciente.",
          form.appointmentStageId,
          (v) => set({ appointmentStageId: v }),
        )}
        {stageSelect(
          "Compareceu",
          "Ao marcar a consulta como realizada.",
          form.attendedStageId,
          (v) => set({ attendedStageId: v }),
        )}
        <div className="space-y-2">
          {stageSelect(
            "Faltou",
            "Ao marcar a falta (o gatilho de workflow dispara de qualquer jeito).",
            form.noShowStageId,
            (v) => set({ noShowStageId: v }),
            form.noShowMarkLost,
          )}
          <label className="flex items-center gap-2 text-sm">
            <Checkbox
              checked={form.noShowMarkLost}
              disabled={!form.enabled}
              onCheckedChange={(c) => set({ noShowMarkLost: c === true })}
            />
            Marcar o negócio como perdido na falta
          </label>
        </div>
        <div className="space-y-2">
          {stageSelect(
            "Orçamento aprovado",
            "Ao aprovar o orçamento do paciente.",
            form.budgetApprovedStageId,
            (v) => set({ budgetApprovedStageId: v }),
          )}
          <label className="flex items-center gap-2 text-sm">
            <Checkbox
              checked={form.budgetUpdatesValue}
              disabled={!form.enabled}
              onCheckedChange={(c) => set({ budgetUpdatesValue: c === true })}
            />
            Atualizar o valor do negócio com o total aprovado
          </label>
        </div>
      </div>

      <label className="flex items-center gap-2 text-sm">
        <Checkbox
          checked={form.wonOnPayment}
          disabled={!form.enabled}
          onCheckedChange={(c) => set({ wonOnPayment: c === true })}
        />
        Marcar como ganho quando todas as parcelas do orçamento aprovado estiverem pagas
      </label>

      <div className="flex justify-end">
        <Button onClick={() => save.mutate(form)} disabled={save.isPending}>
          Salvar regras
        </Button>
      </div>
    </div>
  );
}
