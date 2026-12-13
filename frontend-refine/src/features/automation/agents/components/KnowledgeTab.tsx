"use client";

import { useState } from "react";
import {
  Archive,
  BookOpen,
  Loader2,
  MessageCircleQuestion,
  Pencil,
  Plus,
  Trash2,
} from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Switch } from "@/components/ui/switch";
import { Textarea } from "@/components/ui/textarea";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import {
  useAnswerQuestion,
  useDeleteKnowledge,
  useIgnoreQuestion,
  useKnowledgeDocuments,
  useSaveKnowledge,
  useUnansweredQuestions,
} from "../hooks/useAgents";
import type { AgentProfile, KnowledgeDocument, KnowledgeSourceType } from "../types/agents.types";

const GLOBAL = "__global__";

function DocumentForm({
  agents,
  doc,
  onDone,
}: {
  agents: AgentProfile[];
  doc: KnowledgeDocument | null;
  onDone: () => void;
}) {
  const save = useSaveKnowledge();
  const [title, setTitle] = useState(doc?.title ?? "");
  const [content, setContent] = useState(doc?.content ?? "");
  const [sourceType, setSourceType] = useState<KnowledgeSourceType>(doc?.sourceType ?? "TEXT");
  const [agent, setAgent] = useState(doc?.agentProfileId ?? GLOBAL);
  const [active, setActive] = useState(doc?.active ?? true);

  return (
    <form
      className="space-y-3 rounded-lg border p-3"
      onSubmit={(e) => {
        e.preventDefault();
        save.mutate(
          {
            id: doc?.id,
            request: {
              title: title.trim(),
              content: content.trim(),
              sourceType,
              agentProfileId: agent === GLOBAL ? null : agent,
              active,
            },
          },
          { onSuccess: onDone },
        );
      }}
    >
      <div className="grid gap-3 sm:grid-cols-3">
        <div className="space-y-1 sm:col-span-2">
          <Label htmlFor="kb-title">Título ou pergunta</Label>
          <Input
            id="kb-title"
            value={title}
            maxLength={200}
            onChange={(e) => setTitle(e.target.value)}
            required
          />
        </div>
        <div className="space-y-1">
          <Label>Tipo</Label>
          <Select value={sourceType} onValueChange={(v) => setSourceType(v as KnowledgeSourceType)}>
            <SelectTrigger aria-label="Tipo">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="TEXT">Texto</SelectItem>
              <SelectItem value="FAQ">Pergunta frequente</SelectItem>
            </SelectContent>
          </Select>
        </div>
      </div>
      <div className="space-y-1">
        <Label htmlFor="kb-content">Conteúdo</Label>
        <Textarea
          id="kb-content"
          rows={6}
          maxLength={20000}
          value={content}
          onChange={(e) => setContent(e.target.value)}
          placeholder="Ex.: Atendemos de segunda a sexta, das 8h às 18h. Estacionamento gratuito."
          required
        />
      </div>
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div className="space-y-1">
          <Label>Vale para</Label>
          <Select value={agent} onValueChange={setAgent}>
            <SelectTrigger className="w-60" aria-label="Vale para">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value={GLOBAL}>Todos os agentes</SelectItem>
              {agents.map((a) => (
                <SelectItem key={a.id} value={a.id}>
                  Só {a.name}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>
        <label className="flex items-center gap-2 text-sm">
          <Switch checked={active} onCheckedChange={setActive} aria-label="Ativo" />
          Ativo
        </label>
        <div className="flex gap-2">
          <Button type="button" variant="outline" onClick={onDone}>
            Cancelar
          </Button>
          <Button type="submit" disabled={save.isPending || !title.trim() || !content.trim()}>
            {save.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
            Salvar
          </Button>
        </div>
      </div>
    </form>
  );
}

function QuestionItem({ id, text, agentName }: { id: string; text: string; agentName?: string }) {
  const answer = useAnswerQuestion();
  const ignore = useIgnoreQuestion();
  const [reply, setReply] = useState("");
  const [open, setOpen] = useState(false);

  return (
    <li className="space-y-2 rounded-lg border p-3">
      <p className="text-sm font-medium">“{text}”</p>
      {agentName && <p className="text-xs text-muted-foreground">Agente: {agentName}</p>}
      {open ? (
        <form
          className="space-y-2"
          onSubmit={(e) => {
            e.preventDefault();
            answer.mutate({ id, answer: reply.trim() }, { onSuccess: () => setOpen(false) });
          }}
        >
          <Textarea
            rows={3}
            value={reply}
            maxLength={5000}
            onChange={(e) => setReply(e.target.value)}
            aria-label="Resposta"
            placeholder="Escreva a resposta. Ela entra na base e o agente passa a usar."
          />
          <div className="flex justify-end gap-2">
            <Button type="button" size="sm" variant="outline" onClick={() => setOpen(false)}>
              Cancelar
            </Button>
            <Button type="submit" size="sm" disabled={answer.isPending || !reply.trim()}>
              Salvar resposta
            </Button>
          </div>
        </form>
      ) : (
        <div className="flex gap-2">
          <Button size="sm" onClick={() => setOpen(true)}>
            Responder
          </Button>
          <Button
            size="sm"
            variant="ghost"
            disabled={ignore.isPending}
            onClick={() => ignore.mutate(id)}
          >
            <Archive className="mr-1 h-3.5 w-3.5" />
            Arquivar
          </Button>
        </div>
      )}
    </li>
  );
}

/** Aba "Base de conhecimento" + fila de perguntas que a IA não soube responder. */
export function KnowledgeTab({ agents }: { agents: AgentProfile[] }) {
  const docs = useKnowledgeDocuments();
  const questions = useUnansweredQuestions("OPEN");
  const remove = useDeleteKnowledge();
  const [editing, setEditing] = useState<KnowledgeDocument | null | "new">(null);
  const agentName = (id: string | null) => agents.find((a) => a.id === id)?.name;

  return (
    <div className="grid gap-4 lg:grid-cols-[2fr_1fr]">
      <Card>
        <CardHeader className="flex flex-row items-start justify-between gap-2 space-y-0">
          <div>
            <CardTitle className="flex items-center gap-2">
              <BookOpen className="h-4 w-4 text-primary" />
              Base de conhecimento
            </CardTitle>
            <CardDescription>
              Textos e perguntas frequentes que os agentes consultam antes de responder.
            </CardDescription>
          </div>
          {editing === null && (
            <Button size="sm" onClick={() => setEditing("new")}>
              <Plus className="mr-1 h-4 w-4" />
              Adicionar
            </Button>
          )}
        </CardHeader>
        <CardContent className="space-y-3">
          {editing !== null && (
            <DocumentForm
              key={editing === "new" ? "new" : editing.id}
              agents={agents}
              doc={editing === "new" ? null : editing}
              onDone={() => setEditing(null)}
            />
          )}
          {(docs.data ?? []).length === 0 && !docs.isLoading && editing === null && (
            <p className="py-6 text-center text-sm text-muted-foreground">
              Base vazia. Comece pelo horário, endereço, preços e políticas.
            </p>
          )}
          <ul className="space-y-2">
            {(docs.data ?? []).map((d) => (
              <li
                key={d.id}
                className="flex items-start justify-between gap-2 rounded-lg border p-3"
              >
                <div className="min-w-0">
                  <p className="flex flex-wrap items-center gap-2 text-sm font-medium">
                    {d.title}
                    <Badge variant="outline" className="text-[10px]">
                      {d.sourceType === "FAQ" ? "FAQ" : "Texto"}
                    </Badge>
                    {!d.active && <Badge variant="secondary">Inativo</Badge>}
                  </p>
                  <p className="line-clamp-2 text-xs text-muted-foreground">{d.content}</p>
                  <p className="text-[11px] text-muted-foreground">
                    {d.agentProfileId
                      ? `Só ${agentName(d.agentProfileId) ?? "um agente"}`
                      : "Todos os agentes"}
                  </p>
                </div>
                <div className="flex shrink-0 gap-1">
                  <Button
                    size="icon"
                    variant="ghost"
                    aria-label="Editar"
                    onClick={() => setEditing(d)}
                  >
                    <Pencil className="h-4 w-4" />
                  </Button>
                  <Button
                    size="icon"
                    variant="ghost"
                    aria-label="Remover"
                    disabled={remove.isPending}
                    onClick={() => remove.mutate(d.id)}
                  >
                    <Trash2 className="h-4 w-4" />
                  </Button>
                </div>
              </li>
            ))}
          </ul>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
            <MessageCircleQuestion className="h-4 w-4 text-primary" />
            Perguntas sem resposta
            {(questions.data ?? []).length > 0 && (
              <Badge variant="destructive">{questions.data?.length}</Badge>
            )}
          </CardTitle>
          <CardDescription>
            O que os clientes perguntaram e a IA não soube. Responder ensina o agente.
          </CardDescription>
        </CardHeader>
        <CardContent>
          {(questions.data ?? []).length === 0 ? (
            <p className="py-6 text-center text-sm text-muted-foreground">
              Nenhuma pergunta pendente.
            </p>
          ) : (
            <ul className="space-y-2">
              {(questions.data ?? []).map((q) => (
                <QuestionItem
                  key={q.id}
                  id={q.id}
                  text={q.questionText}
                  agentName={agentName(q.agentProfileId)}
                />
              ))}
            </ul>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
