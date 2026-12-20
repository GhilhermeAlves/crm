"use client";

import { useEffect, useState } from "react";
import { Sparkles } from "lucide-react";
import { useWatch, type Control, type UseFormSetValue } from "react-hook-form";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { FormControl, FormField, FormItem, FormLabel, FormMessage } from "@/components/ui/form";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAgentsOverview } from "@/features/automation/agents/hooks/useAgents";
import {
  EmailSamples,
  type EmailSample,
} from "@/features/automation/campaigns/components/EmailSamples";
import { useWorkflowEmailPreview } from "../../hooks/useWorkflows";
import type { WorkflowFormValues } from "../../schemas/workflow.schema";

type Props = {
  index: number;
  control: Control<WorkflowFormValues>;
  setValue: UseFormSetValue<WorkflowFormValues>;
  /** Etapa da condição do workflow, para a amostra falar dela. */
  stageName?: string;
};

/** Campos da ação "Enviar e-mail escrito pela IA": agente, objetivo, limites e amostra. */
export function AiEmailActionFields({ index, control, setValue, stageName }: Props) {
  const { user } = useAuth();
  const { data: overview } = useAgentsOverview();
  const preview = useWorkflowEmailPreview(user?.companyId ?? null);
  const [sample, setSample] = useState<EmailSample | null>(null);
  const agentProfileId = useWatch({ control, name: `actions.${index}.agentProfileId` });
  const objective = useWatch({ control, name: `actions.${index}.objective` });
  const previewedAt = useWatch({ control, name: `actions.${index}.previewedAt` });

  const maxSends = useWatch({ control, name: `actions.${index}.maxSends` });
  const everyHours = useWatch({ control, name: `actions.${index}.everyHours` });
  // Ação recém-escolhida: já vem com os limites padrão (só ao montar, para poder apagar ao digitar).
  useEffect(() => {
    if (!maxSends) setValue(`actions.${index}.maxSends`, "2");
    if (!everyHours) setValue(`actions.${index}.everyHours`, "72");
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [index, setValue]);

  const all = (overview?.agents ?? []).filter((a) => a.active !== false);
  const agents = [
    ...all.filter((a) => a.category === "EMAIL"),
    ...all.filter((a) => a.category !== "EMAIL"),
  ];

  // Mudou agente ou objetivo: a amostra antiga não vale mais.
  const invalidateSample = () => {
    setValue(`actions.${index}.previewedAt`, undefined);
    setSample(null);
  };

  const generate = () => {
    if (!agentProfileId || !objective?.trim()) return;
    preview.mutate(
      { agentProfileId, objective: objective.trim(), stageName },
      {
        onSuccess: (data) => {
          setSample(data);
          setValue(`actions.${index}.previewedAt`, new Date().toISOString());
        },
      },
    );
  };

  return (
    <div className="space-y-3">
      <FormField
        control={control}
        name={`actions.${index}.agentProfileId`}
        render={({ field }) => (
          <FormItem>
            <FormLabel>Agente que escreve</FormLabel>
            <Select
              value={field.value || undefined}
              onValueChange={(v) => {
                field.onChange(v);
                invalidateSample();
              }}
            >
              <FormControl>
                <SelectTrigger aria-label="Agente que escreve">
                  <SelectValue placeholder="Escolha o agente" />
                </SelectTrigger>
              </FormControl>
              <SelectContent>
                {agents.map((a) => (
                  <SelectItem key={a.id} value={a.id}>
                    {a.name}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
            <FormMessage />
          </FormItem>
        )}
      />
      <FormField
        control={control}
        name={`actions.${index}.objective`}
        render={({ field }) => (
          <FormItem>
            <FormLabel>Objetivo do e-mail</FormLabel>
            <FormControl>
              <Textarea
                rows={3}
                placeholder="Ex.: retomar o orçamento e oferecer ajustar a quantidade"
                {...field}
                onChange={(e) => {
                  field.onChange(e);
                  invalidateSample();
                }}
              />
            </FormControl>
            <FormMessage />
          </FormItem>
        )}
      />
      <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
        <FormField
          control={control}
          name={`actions.${index}.maxSends`}
          render={({ field }) => (
            <FormItem>
              <FormLabel>Máximo de e-mails por negócio</FormLabel>
              <FormControl>
                <Input type="number" min={1} max={5} {...field} />
              </FormControl>
              <FormMessage />
            </FormItem>
          )}
        />
        <FormField
          control={control}
          name={`actions.${index}.everyHours`}
          render={({ field }) => (
            <FormItem>
              <FormLabel>Intervalo entre e-mails (dias)</FormLabel>
              <FormControl>
                <Input
                  type="number"
                  min={1}
                  max={14}
                  value={field.value ? String(Math.round(Number(field.value) / 24)) : ""}
                  onChange={(e) =>
                    field.onChange(e.target.value ? String(Number(e.target.value) * 24) : "")
                  }
                  onBlur={field.onBlur}
                  name={field.name}
                  ref={field.ref}
                />
              </FormControl>
              <FormMessage />
            </FormItem>
          )}
        />
      </div>
      <p className="text-xs text-muted-foreground">
        Para sozinho quando o negócio muda de etapa, é ganho ou perdido, ou o contato pede para
        sair.
      </p>
      <div className="flex flex-wrap items-center gap-3">
        <Button
          type="button"
          variant="outline"
          size="sm"
          onClick={generate}
          disabled={preview.isPending || !agentProfileId || !objective?.trim()}
        >
          <Sparkles className="mr-2 h-4 w-4" />
          {preview.isPending ? "Gerando…" : "Gerar amostra"}
        </Button>
        {previewedAt ? (
          <span className="text-xs text-emerald-700">Amostra conferida</span>
        ) : (
          <span className="text-xs text-muted-foreground">
            Gere a amostra antes de ativar o workflow.
          </span>
        )}
      </div>
      {sample && <EmailSamples samples={[sample]} />}
    </div>
  );
}
