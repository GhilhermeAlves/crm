"use client";

import { useEffect, useState } from "react";
import { Loader2 } from "lucide-react";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { useCreateAgent, useUpdateAgent } from "../hooks/useAgents";
import {
  CATEGORY_LABELS,
  type AgentCategory,
  type AgentProfile,
  type AvatarCategory,
} from "../types/agents.types";
import { AVATARS, AVATAR_CATEGORY_LABELS } from "./avatars";

const NONE = "__none__";

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  /** Sem agente = "Novo agente de IA"; com agente = edição. */
  agent?: AgentProfile | null;
  /** Outros agentes, para o encadeamento ("quando ele termina"). */
  agents?: AgentProfile[];
  /** Chamado com o agente recém-criado (ex.: abrir a configuração completa). */
  onCreated?: (agent: AgentProfile) => void;
};

/**
 * Modal "Novo agente de IA" (criação incremental: avatar, nome, descrição e
 * instruções). Na edição mostra também categoria e o próximo agente.
 */
export function AgentFormDialog({ open, onOpenChange, agent, agents = [], onCreated }: Props) {
  const create = useCreateAgent();
  const update = useUpdateAgent();
  const editing = !!agent;

  const [avatarCategory, setAvatarCategory] = useState<AvatarCategory>("ROBOS");
  const [avatarId, setAvatarId] = useState<string>(AVATARS.ROBOS[0].id);
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [instructions, setInstructions] = useState("");
  const [category, setCategory] = useState<AgentCategory>("ATENDIMENTO");
  const [next, setNext] = useState<string>(NONE);

  useEffect(() => {
    if (!open) return;
    setAvatarCategory(agent?.avatarCategory ?? "ROBOS");
    setAvatarId(agent?.avatarId ?? AVATARS[agent?.avatarCategory ?? "ROBOS"][0].id);
    setName(agent?.name ?? "");
    setDescription(agent?.description ?? "");
    setInstructions(agent?.instructions ?? "");
    setCategory(agent?.category ?? "ATENDIMENTO");
    setNext(agent?.nextAgentProfileId ?? NONE);
  }, [open, agent]);

  const pending = create.isPending || update.isPending;

  const submit = () => {
    const request = {
      name: name.trim(),
      description: description.trim() || null,
      instructions: instructions.trim() || null,
      avatarCategory,
      avatarId,
      category,
    };
    const done = { onSuccess: () => onOpenChange(false) };
    if (agent) {
      update.mutate(
        {
          id: agent.id,
          request: {
            ...request,
            persona: agent.persona,
            objective: agent.objective,
            tone: agent.tone,
            rulesConversation: agent.rulesConversation,
            rulesSystem: agent.rulesSystem,
            rulesVoice: agent.rulesVoice,
            voiceEnabled: agent.voiceEnabled,
            nextAgentProfileId: next === NONE ? null : next,
          },
        },
        done,
      );
    } else {
      create.mutate(request, {
        onSuccess: (created) => {
          onOpenChange(false);
          onCreated?.(created);
        },
      });
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[90dvh] overflow-y-auto sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>{editing ? "Editar agente de IA" : "Novo agente de IA"}</DialogTitle>
          <DialogDescription>
            Escolha um rosto, dê um nome e diga como ele deve atender. Dá para detalhar depois.
          </DialogDescription>
        </DialogHeader>

        <form
          className="space-y-4"
          onSubmit={(e) => {
            e.preventDefault();
            if (name.trim()) submit();
          }}
        >
          <div className="space-y-2">
            <Label>Avatar</Label>
            <div className="flex flex-wrap gap-1" role="tablist" aria-label="Categoria de avatar">
              {(Object.keys(AVATARS) as AvatarCategory[]).map((cat) => (
                <Button
                  key={cat}
                  type="button"
                  role="tab"
                  aria-selected={avatarCategory === cat}
                  size="sm"
                  variant={avatarCategory === cat ? "default" : "outline"}
                  onClick={() => {
                    setAvatarCategory(cat);
                    setAvatarId(AVATARS[cat][0].id);
                  }}
                >
                  {AVATAR_CATEGORY_LABELS[cat]}
                </Button>
              ))}
            </div>
            <div className="grid grid-cols-6 gap-2">
              {AVATARS[avatarCategory].map((a) => (
                <button
                  key={a.id}
                  type="button"
                  aria-label={`Avatar ${a.id}`}
                  aria-pressed={avatarId === a.id}
                  onClick={() => setAvatarId(a.id)}
                  className={cn(
                    "flex h-11 items-center justify-center rounded-full text-xl ring-offset-2 transition",
                    a.bg,
                    avatarId === a.id ? "ring-2 ring-primary" : "hover:ring-2 hover:ring-muted",
                  )}
                >
                  {a.glyph}
                </button>
              ))}
            </div>
          </div>

          <div className="space-y-1">
            <Label htmlFor="agent-name">Nome</Label>
            <Input
              id="agent-name"
              value={name}
              maxLength={120}
              onChange={(e) => setName(e.target.value)}
              placeholder="Ex.: Ana da recepção"
              required
            />
          </div>

          <div className="space-y-1">
            <Label htmlFor="agent-description">Descrição</Label>
            <Input
              id="agent-description"
              value={description}
              maxLength={500}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="O que esse agente faz, em uma frase"
            />
          </div>

          <div className="space-y-1">
            <Label htmlFor="agent-instructions">Instruções</Label>
            <Textarea
              id="agent-instructions"
              value={instructions}
              maxLength={8000}
              rows={6}
              onChange={(e) => setInstructions(e.target.value)}
              placeholder={
                "Uma instrução por linha. Ex.:\nCumprimente pelo nome.\nNunca passe preço sem consultar a base."
              }
            />
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1">
              <Label>Categoria</Label>
              <Select value={category} onValueChange={(v) => setCategory(v as AgentCategory)}>
                <SelectTrigger aria-label="Categoria">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {(Object.keys(CATEGORY_LABELS) as AgentCategory[]).map((c) => (
                    <SelectItem key={c} value={c}>
                      {CATEGORY_LABELS[c]}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            {editing && (
              <div className="space-y-1">
                <Label>Quando ele termina, passa para</Label>
                <Select value={next} onValueChange={setNext}>
                  <SelectTrigger aria-label="Próximo agente">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value={NONE}>Ninguém (continua com ele)</SelectItem>
                    {agents
                      .filter((a) => a.id !== agent?.id)
                      .map((a) => (
                        <SelectItem key={a.id} value={a.id}>
                          {a.name}
                        </SelectItem>
                      ))}
                  </SelectContent>
                </Select>
              </div>
            )}
          </div>

          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Cancelar
            </Button>
            <Button type="submit" disabled={pending || !name.trim()}>
              {pending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
              {editing ? "Salvar" : "Criar agente"}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
