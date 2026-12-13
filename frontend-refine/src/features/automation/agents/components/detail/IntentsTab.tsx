"use client";

import { useState } from "react";
import { Loader2, Plus, Sparkles, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { useProposeIntents } from "../../hooks/useAgents";
import type { AgentIntent } from "../../types/agents.types";
import type { DraftProps } from "./draft";
import { Section } from "./Section";

const EMPTY_INTENT: AgentIntent = { name: "", description: null, examples: [], action: null };

/** Aba Intenções: proposta assistida (não grava até salvar) e edição manual. */
export function IntentsTab({ agent, draft, onSettings }: DraftProps) {
  const propose = useProposeIntents();
  const [description, setDescription] = useState("");
  const intents = draft.settings.intents;

  const setIntents = (next: AgentIntent[]) => onSettings({ intents: next });
  const patch = (index: number, value: Partial<AgentIntent>) =>
    setIntents(intents.map((it, i) => (i === index ? { ...it, ...value } : it)));

  return (
    <div className="space-y-4">
      <Section
        title="Descreva o que o Agente de IA deve fazer"
        description="A IA propõe intenções a partir do texto. Revise e clique em Salvar alterações para gravar."
      >
        <Textarea
          rows={4}
          value={description}
          placeholder="Ex.: Atender dúvidas de preço, marcar avaliação e passar reclamações para um humano."
          onChange={(e) => setDescription(e.target.value)}
        />
        <div className="flex flex-wrap items-center justify-between gap-2">
          <p className="text-xs text-muted-foreground">
            Consome crédito de IA da carteira. Nada é gravado até você salvar.
          </p>
          <Button
            type="button"
            disabled={!description.trim() || propose.isPending}
            onClick={() =>
              propose.mutate(
                { id: agent.id, description },
                { onSuccess: (r) => setIntents([...intents, ...r.intents]) },
              )
            }
          >
            {propose.isPending ? (
              <Loader2 className="mr-2 h-4 w-4 animate-spin" />
            ) : (
              <Sparkles className="mr-2 h-4 w-4" />
            )}
            Propor intenções
          </Button>
        </div>
      </Section>

      <div className="flex items-center justify-between">
        <h3 className="font-semibold">Intenções ({intents.length})</h3>
        <Button
          type="button"
          variant="outline"
          onClick={() => setIntents([...intents, { ...EMPTY_INTENT }])}
        >
          <Plus className="mr-2 h-4 w-4" />
          Nova intenção
        </Button>
      </div>

      {intents.length === 0 && (
        <p className="rounded-lg border border-dashed p-6 text-center text-sm text-muted-foreground">
          Nenhuma intenção ainda. Proponha com a IA ou crie uma nova.
        </p>
      )}

      {intents.map((intent, index) => (
        <div key={index} className="space-y-3 rounded-lg border p-4">
          <div className="flex items-end gap-2">
            <div className="flex-1 space-y-1">
              <Label htmlFor={`intent-name-${index}`}>Nome</Label>
              <Input
                id={`intent-name-${index}`}
                value={intent.name}
                onChange={(e) => patch(index, { name: e.target.value })}
              />
            </div>
            <Button
              type="button"
              variant="ghost"
              size="icon"
              aria-label={`Remover intenção ${intent.name}`}
              onClick={() => setIntents(intents.filter((_, i) => i !== index))}
            >
              <Trash2 className="h-4 w-4" />
            </Button>
          </div>
          <div className="space-y-1">
            <Label>Quando acontece</Label>
            <Textarea
              rows={2}
              value={intent.description ?? ""}
              onChange={(e) => patch(index, { description: e.target.value || null })}
            />
          </div>
          <div className="space-y-1">
            <Label>Exemplos do cliente (um por linha)</Label>
            <Textarea
              rows={2}
              value={intent.examples.join("\n")}
              onChange={(e) =>
                patch(index, { examples: e.target.value.split("\n").filter((l) => l.trim()) })
              }
            />
          </div>
          <div className="space-y-1">
            <Label>O que o agente faz</Label>
            <Input
              value={intent.action ?? ""}
              onChange={(e) => patch(index, { action: e.target.value || null })}
            />
          </div>
        </div>
      ))}
    </div>
  );
}
