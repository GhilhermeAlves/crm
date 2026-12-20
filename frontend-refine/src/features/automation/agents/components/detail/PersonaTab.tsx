"use client";

import { useState } from "react";
import { Link2, X } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Switch } from "@/components/ui/switch";
import { Textarea } from "@/components/ui/textarea";
import { cn } from "@/lib/utils";
import {
  CATEGORY_LABELS,
  MAX_FORBIDDEN_TOPICS,
  type AgentCategory,
  type AvatarCategory,
  type BehaviorFlags,
  type BusinessHoursMode,
  type LanguageMode,
  type OutOfHoursAction,
  type ResponseLength,
  type ToneOfVoice,
} from "../../types/agents.types";
import { modelChoices, useAiModels } from "@/features/automation/ai/hooks/useAiModels";
import { AVATARS, AVATAR_CATEGORY_LABELS } from "../avatars";
import type { DraftProps } from "./draft";
import { FieldRow, Section } from "./Section";

const TONES: Record<ToneOfVoice, string> = {
  AMIGAVEL: "Amigável",
  FORMAL: "Formal",
  DIVERTIDO: "Divertido",
  OBJETIVO: "Objetivo",
};
const LENGTHS: Record<ResponseLength, string> = {
  CURTAS: "Curtas",
  EQUILIBRADAS: "Equilibradas",
  DETALHADAS: "Detalhadas",
};

const FLAGS: { key: keyof BehaviorFlags; label: string; help: string }[] = [
  { key: "useEmojis", label: "Usar emojis", help: "Com moderação, para deixar a conversa leve." },
  {
    key: "handoffOnUnknown",
    label: "Passar para a equipe quando não souber",
    help: "Registra a pergunta em “Perguntas sem resposta”.",
  },
  { key: "canSchedule", label: "Pode marcar na agenda", help: "Só em horários livres da agenda." },
  {
    key: "debounceMessages",
    label: "Esperar o cliente terminar de escrever",
    help: "Agrupa mensagens seguidas antes de responder.",
  },
  { key: "understandAudio", label: "Entender áudios", help: "Transcreve os áudios recebidos." },
  { key: "replyWithAudio", label: "Responder com áudio", help: "Quando o cliente manda áudio." },
];

type Props = DraftProps & { onLinkChannel: () => void };

/** Aba Persona: os 9 blocos de configuração do agente. */
export function PersonaTab({ agent, draft, onChange, onSettings, onLinkChannel }: Props) {
  const s = draft.settings;
  const aiModels = useAiModels();
  const [topic, setTopic] = useState("");
  const avatarCategory = (draft.avatarCategory ?? "ROBOS") as AvatarCategory;
  const addTopic = () => {
    const t = topic.trim();
    if (!t || s.forbiddenTopics.includes(t) || s.forbiddenTopics.length >= MAX_FORBIDDEN_TOPICS)
      return;
    onSettings({ forbiddenTopics: [...s.forbiddenTopics, t] });
    setTopic("");
  };

  return (
    <div className="space-y-4">
      <Section number={1} title="Identidade" description="Como o agente se apresenta.">
        <div className="grid gap-4 md:grid-cols-2">
          <div className="space-y-1.5">
            <Label htmlFor="agent-name">Nome</Label>
            <Input
              id="agent-name"
              value={draft.name}
              maxLength={120}
              onChange={(e) => onChange({ name: e.target.value })}
            />
          </div>
          <div className="space-y-1.5">
            <Label>Categoria</Label>
            <Select
              value={draft.category}
              onValueChange={(v) => onChange({ category: v as AgentCategory })}
            >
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
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="agent-description">Descrição</Label>
          <Input
            id="agent-description"
            value={draft.description ?? ""}
            maxLength={500}
            onChange={(e) => onChange({ description: e.target.value })}
          />
        </div>
        <div className="space-y-2">
          <Label>Avatar</Label>
          <div className="flex flex-wrap gap-1.5">
            {(Object.keys(AVATARS) as AvatarCategory[]).map((cat) => (
              <Button
                key={cat}
                type="button"
                size="sm"
                variant={avatarCategory === cat ? "default" : "outline"}
                onClick={() => onChange({ avatarCategory: cat, avatarId: AVATARS[cat][0].id })}
              >
                {AVATAR_CATEGORY_LABELS[cat]}
              </Button>
            ))}
          </div>
          <div className="flex flex-wrap gap-2">
            {AVATARS[avatarCategory].map((a) => (
              <button
                key={a.id}
                type="button"
                aria-label={`Avatar ${a.id}`}
                className={cn(
                  "flex h-10 w-10 items-center justify-center rounded-full text-xl",
                  a.bg,
                  draft.avatarId === a.id && "ring-2 ring-primary ring-offset-2",
                )}
                onClick={() => onChange({ avatarId: a.id })}
              >
                {a.glyph}
              </button>
            ))}
          </div>
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="agent-greeting">Saudação de abertura</Label>
          <Input
            id="agent-greeting"
            placeholder="Ex.: Oi! Sou a Ana, da Loja X. Como posso ajudar?"
            value={s.greetingMessage ?? ""}
            maxLength={500}
            onChange={(e) => onSettings({ greetingMessage: e.target.value || null })}
          />
          <p className="text-xs text-muted-foreground">
            Abre a primeira resposta de cada conversa.
          </p>
        </div>
      </Section>

      <Section
        number={2}
        title="Canais de atendimento"
        description="Números de WhatsApp em que este agente responde."
      >
        {agent.category === "EMAIL" ? (
          <p className="text-sm text-muted-foreground">Usado em campanhas e workflows</p>
        ) : (
          <>
            <div className="flex flex-wrap items-center gap-2">
              {agent.channels.length > 0 ? (
                agent.channels.map((c) => (
                  <Badge key={c.id} variant="outline" className="font-normal">
                    {c.name}
                    {c.externalId ? ` · ${c.externalId}` : ""}
                  </Badge>
                ))
              ) : (
                <span className="text-sm text-muted-foreground">
                  {agent.isDefault
                    ? "Atende os números sem agente vinculado."
                    : "Nenhum número vinculado."}
                </span>
              )}
              <Button size="sm" variant="outline" onClick={onLinkChannel}>
                <Link2 className="mr-1 h-3.5 w-3.5" />
                Vincular número
              </Button>
            </div>
          </>
        )}
      </Section>

      <Section number={3} title="Modelo e criatividade">
        <div className="grid gap-4 md:grid-cols-2">
          <div className="space-y-1.5">
            <Label>Modelo</Label>
            <Select value={s.modelName} onValueChange={(v) => onSettings({ modelName: v })}>
              <SelectTrigger aria-label="Modelo">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {modelChoices(aiModels.data?.models, s.modelName).map((m) => (
                  <SelectItem key={m} value={m}>
                    {m}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="agent-temperature">
              Criatividade: {Number(s.temperature).toFixed(2)}
            </Label>
            <input
              id="agent-temperature"
              type="range"
              min={0}
              max={1}
              step={0.05}
              value={s.temperature}
              className="w-full accent-primary"
              onChange={(e) => onSettings({ temperature: Number(e.target.value) })}
            />
            <p className="flex justify-between text-xs text-muted-foreground">
              <span>Mais preciso</span>
              <span>Mais criativo</span>
            </p>
          </div>
        </div>
      </Section>

      <Section
        number={4}
        title="Instruções"
        description="O que o agente faz, como conduz a conversa e o que precisa coletar."
      >
        <Textarea
          aria-label="Instruções"
          rows={8}
          value={draft.instructions ?? ""}
          onChange={(e) => onChange({ instructions: e.target.value })}
          placeholder="Ex.: Você atende clientes da Loja X. Descubra o que a pessoa procura..."
        />
      </Section>

      <Section number={5} title="Estilo das mensagens">
        <div className="space-y-2">
          <Label>Tom de voz</Label>
          <div className="flex flex-wrap gap-1.5">
            {(Object.keys(TONES) as ToneOfVoice[]).map((t) => (
              <Button
                key={t}
                type="button"
                size="sm"
                variant={s.toneOfVoice === t ? "default" : "outline"}
                onClick={() => onSettings({ toneOfVoice: t })}
              >
                {TONES[t]}
              </Button>
            ))}
          </div>
        </div>
        <div className="space-y-2">
          <Label>Tamanho das respostas</Label>
          <div className="flex flex-wrap gap-1.5">
            {(Object.keys(LENGTHS) as ResponseLength[]).map((l) => (
              <Button
                key={l}
                type="button"
                size="sm"
                variant={s.responseLength === l ? "default" : "outline"}
                onClick={() => onSettings({ responseLength: l })}
              >
                {LENGTHS[l]}
              </Button>
            ))}
          </div>
        </div>
        <FieldRow
          label="Idioma"
          help="Seguir o canal (português) ou responder no idioma do cliente."
        >
          <Select
            value={s.languageMode}
            onValueChange={(v) => onSettings({ languageMode: v as LanguageMode })}
          >
            <SelectTrigger className="w-48" aria-label="Idioma">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="SEGUIR_CANAL">Seguir o canal</SelectItem>
              <SelectItem value="DETECTAR_AUTO">Detectar automaticamente</SelectItem>
            </SelectContent>
          </Select>
        </FieldRow>
      </Section>

      <Section
        number={6}
        title="Memória da conversa"
        description="Quantas mensagens recentes o agente lê antes de responder."
      >
        <div className="flex gap-1.5">
          {([10, 20, 40] as const).map((m) => (
            <Button
              key={m}
              type="button"
              size="sm"
              variant={s.memoryWindow === m ? "default" : "outline"}
              onClick={() => onSettings({ memoryWindow: m })}
            >
              {m} mensagens
            </Button>
          ))}
        </div>
      </Section>

      <Section number={7} title="Comportamento">
        {FLAGS.map((f) => (
          <FieldRow key={f.key} label={f.label} help={f.help}>
            <Switch
              aria-label={f.label}
              checked={s.behaviorFlags[f.key]}
              onCheckedChange={(v) =>
                onSettings({ behaviorFlags: { ...s.behaviorFlags, [f.key]: v } })
              }
            />
          </FieldRow>
        ))}
        <div className="grid gap-4 md:grid-cols-2">
          <div className="space-y-1.5">
            <Label htmlFor="agent-typing">Espera antes de responder (segundos)</Label>
            <Input
              id="agent-typing"
              type="number"
              min={0}
              max={120}
              value={s.typingWaitSeconds ?? ""}
              onChange={(e) =>
                onSettings({
                  typingWaitSeconds: e.target.value === "" ? null : Number(e.target.value),
                })
              }
            />
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="agent-attempts">Tentativas antes de passar para a equipe</Label>
            <Input
              id="agent-attempts"
              type="number"
              min={1}
              max={10}
              value={s.maxFallbackAttempts ?? ""}
              onChange={(e) =>
                onSettings({
                  maxFallbackAttempts: e.target.value === "" ? null : Number(e.target.value),
                })
              }
            />
          </div>
        </div>
      </Section>

      <Section number={8} title="Horário de atendimento">
        <FieldRow label="Quando o agente atende">
          <Select
            value={s.businessHoursMode}
            onValueChange={(v) => onSettings({ businessHoursMode: v as BusinessHoursMode })}
          >
            <SelectTrigger className="w-60" aria-label="Quando o agente atende">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="QUALQUER_HORA">A qualquer hora</SelectItem>
              <SelectItem value="HORARIO_COMERCIAL_CONTA">No horário comercial da conta</SelectItem>
            </SelectContent>
          </Select>
        </FieldRow>
        {s.businessHoursMode === "HORARIO_COMERCIAL_CONTA" && (
          <FieldRow
            label="Fora do horário"
            help="O horário comercial é o da política de SLA padrão do atendimento."
          >
            <Select
              value={s.outOfHoursAction}
              onValueChange={(v) => onSettings({ outOfHoursAction: v as OutOfHoursAction })}
            >
              <SelectTrigger className="w-60" aria-label="Fora do horário">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="AVISAR">Avisar que está fora do horário</SelectItem>
                <SelectItem value="TRANSFERIR">Deixar para a equipe</SelectItem>
                <SelectItem value="IGNORAR">Não responder</SelectItem>
              </SelectContent>
            </Select>
          </FieldRow>
        )}
      </Section>

      <Section
        number={9}
        title="Limites do Agente de IA"
        description="Assuntos sobre os quais o agente nunca fala."
      >
        <div className="flex gap-2">
          <Input
            aria-label="Novo assunto proibido"
            placeholder="Ex.: política"
            value={topic}
            maxLength={200}
            onChange={(e) => setTopic(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Enter") {
                e.preventDefault();
                addTopic();
              }
            }}
          />
          <Button
            type="button"
            variant="outline"
            disabled={!topic.trim() || s.forbiddenTopics.length >= MAX_FORBIDDEN_TOPICS}
            onClick={addTopic}
          >
            Adicionar
          </Button>
        </div>
        <p className="text-xs text-muted-foreground">
          {s.forbiddenTopics.length} de {MAX_FORBIDDEN_TOPICS} assuntos
        </p>
        <div className="flex flex-wrap gap-1.5">
          {s.forbiddenTopics.map((t) => (
            <Badge key={t} variant="secondary" className="gap-1 font-normal">
              {t}
              <button
                type="button"
                aria-label={`Remover ${t}`}
                onClick={() =>
                  onSettings({ forbiddenTopics: s.forbiddenTopics.filter((x) => x !== t) })
                }
              >
                <X className="h-3 w-3" />
              </button>
            </Badge>
          ))}
        </div>
        <p className="rounded-md bg-muted p-3 text-xs text-muted-foreground">
          Sempre vale: sobre preço, prazo, disponibilidade, troca e garantia, o agente responde
          exclusivamente com base na Base de Conhecimento ou nas tools autorizadas.
        </p>
      </Section>
    </div>
  );
}
