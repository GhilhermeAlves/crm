"use client";

import { useRef, useState } from "react";
import { FileUp, Globe, Loader2, Plus, Sparkles, Trash2, Youtube } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import {
  useAddKnowledgeSource,
  useAddTopic,
  useAgentQuestions,
  useAnswerQuestion,
  useDeleteKnowledge,
  useKnowledgeDocuments,
  useKnowledgeTopics,
  useRemoveTopic,
  useSaveKnowledge,
  useUploadKnowledge,
} from "../../hooks/useAgents";
import type { AgentProfile, KnowledgeDocument } from "../../types/agents.types";
import { FaqGeneratorDialog, canGenerateFaqs } from "./FaqGeneratorDialog";
import { Section } from "./Section";

const ACCEPT = ".pdf,.docx,.txt,image/*,video/*";
const STATUS_LABEL = { PROCESSING: "Processando", READY: "Pronto", ERROR: "Erro" } as const;
const NINETY_DAYS_MS = 90 * 24 * 60 * 60 * 1000;

type Mode = "none" | "text" | "site" | "youtube";

/** Aba Base de conhecimento do agente: upload, texto/FAQ, site, YouTube, assuntos e perguntas. */
export function AgentKnowledgeTab({ agent }: { agent: AgentProfile }) {
  const fileRef = useRef<HTMLInputElement>(null);
  const docs = useKnowledgeDocuments();
  const topics = useKnowledgeTopics(agent.id);
  const questions = useAgentQuestions(agent.id);
  const upload = useUploadKnowledge();
  const addSource = useAddKnowledgeSource();
  const save = useSaveKnowledge();
  const remove = useDeleteKnowledge();
  const addTopic = useAddTopic();
  const removeTopic = useRemoveTopic();
  const answer = useAnswerQuestion();

  const [mode, setMode] = useState<Mode>("none");
  const [title, setTitle] = useState("");
  const [content, setContent] = useState("");
  const [url, setUrl] = useState("");
  const [topicName, setTopicName] = useState("");
  const [answers, setAnswers] = useState<Record<string, string>>({});
  const [faqSource, setFaqSource] = useState<KnowledgeDocument | null>(null);

  const mine = (docs.data ?? []).filter(
    (d) => d.agentProfileId === agent.id || d.agentProfileId == null,
  );
  const since = Date.now() - NINETY_DAYS_MS;
  const open = (questions.data ?? []).filter(
    (q) => q.status === "OPEN" && (!q.createdAt || new Date(q.createdAt).getTime() >= since),
  );

  const reset = () => {
    setMode("none");
    setTitle("");
    setContent("");
    setUrl("");
  };

  return (
    <div className="space-y-4">
      <Section title="Adicionar conteúdo">
        <button
          type="button"
          className="flex w-full flex-col items-center gap-2 rounded-lg border-2 border-dashed p-6 text-sm text-muted-foreground hover:bg-muted/40"
          onClick={() => fileRef.current?.click()}
          onDragOver={(e) => e.preventDefault()}
          onDrop={(e) => {
            e.preventDefault();
            const file = e.dataTransfer.files?.[0];
            if (file) upload.mutate({ file, agentProfileId: agent.id });
          }}
        >
          {upload.isPending ? (
            <Loader2 className="h-6 w-6 animate-spin" />
          ) : (
            <FileUp className="h-6 w-6" />
          )}
          <span>Arraste ou clique para enviar PDF, DOCX, TXT, imagem ou vídeo</span>
          <span className="text-xs">Leitura de documentos: R$ 0,03 a cada 100 páginas.</span>
        </button>
        <input
          ref={fileRef}
          type="file"
          accept={ACCEPT}
          className="hidden"
          data-testid="knowledge-file"
          onChange={(e) => {
            const file = e.target.files?.[0];
            if (file) upload.mutate({ file, agentProfileId: agent.id });
            e.target.value = "";
          }}
        />
        <div className="flex flex-wrap gap-2">
          <Button type="button" variant="outline" onClick={() => setMode("text")}>
            <Plus className="mr-2 h-4 w-4" />
            Adicionar texto / FAQ
          </Button>
          <Button type="button" variant="outline" onClick={() => setMode("site")}>
            <Globe className="mr-2 h-4 w-4" />
            Adicionar site
          </Button>
          <Button type="button" variant="outline" onClick={() => setMode("youtube")}>
            <Youtube className="mr-2 h-4 w-4" />
            Adicionar vídeo do YouTube
          </Button>
        </div>

        {mode === "text" && (
          <div className="space-y-2 rounded-lg border p-3">
            <Input placeholder="Título" value={title} onChange={(e) => setTitle(e.target.value)} />
            <Textarea
              rows={5}
              placeholder="Conteúdo ou perguntas e respostas"
              value={content}
              onChange={(e) => setContent(e.target.value)}
            />
            <div className="flex justify-end gap-2">
              <Button type="button" variant="ghost" onClick={reset}>
                Cancelar
              </Button>
              <Button
                type="button"
                disabled={!title.trim() || !content.trim() || save.isPending}
                onClick={() =>
                  save.mutate(
                    { request: { title, content, sourceType: "TEXT", agentProfileId: agent.id } },
                    { onSuccess: reset },
                  )
                }
              >
                Salvar
              </Button>
            </div>
          </div>
        )}

        {(mode === "site" || mode === "youtube") && (
          <div className="flex gap-2 rounded-lg border p-3">
            <Input
              placeholder={mode === "site" ? "https://seusite.com.br" : "https://youtube.com/..."}
              value={url}
              onChange={(e) => setUrl(e.target.value)}
            />
            <Button type="button" variant="ghost" onClick={reset}>
              Cancelar
            </Button>
            <Button
              type="button"
              disabled={!url.trim() || addSource.isPending}
              onClick={() =>
                addSource.mutate(
                  { kind: mode, url, agentProfileId: agent.id },
                  { onSuccess: reset },
                )
              }
            >
              Adicionar
            </Button>
          </div>
        )}
      </Section>

      <Section title="Assuntos" description="Agrupe os conteúdos por assunto.">
        <div className="flex gap-2">
          <Input
            placeholder="Novo assunto. Ex.: Preços"
            value={topicName}
            onChange={(e) => setTopicName(e.target.value)}
          />
          <Button
            type="button"
            disabled={!topicName.trim() || addTopic.isPending}
            onClick={() =>
              addTopic.mutate(
                { name: topicName.trim(), agentProfileId: agent.id },
                { onSuccess: () => setTopicName("") },
              )
            }
          >
            Criar
          </Button>
        </div>
        <div className="flex flex-wrap gap-1.5">
          {(topics.data ?? []).map((t) => (
            <Badge key={t.id} variant="secondary" className="gap-1 font-normal">
              {t.name}
              <button
                type="button"
                aria-label={`Remover assunto ${t.name}`}
                onClick={() => removeTopic.mutate(t.id)}
              >
                <Trash2 className="h-3 w-3" />
              </button>
            </Badge>
          ))}
        </div>
      </Section>

      <Section title={`Conteúdos (${mine.length})`}>
        {mine.length === 0 ? (
          <p className="text-sm text-muted-foreground">Nada cadastrado ainda.</p>
        ) : (
          <ul className="divide-y">
            {mine.map((d) => (
              <li key={d.id} className="flex items-center gap-2 py-2 text-sm">
                <span className="flex-1 truncate">{d.title}</span>
                {d.agentProfileId == null && <Badge variant="outline">Toda a empresa</Badge>}
                <Badge variant={d.processingStatus === "ERROR" ? "destructive" : "secondary"}>
                  {STATUS_LABEL[d.processingStatus] ?? d.processingStatus}
                </Badge>
                {canGenerateFaqs(d) && (
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    aria-label={`Gerar perguntas de ${d.title}`}
                    onClick={() => setFaqSource(d)}
                  >
                    <Sparkles className="mr-1 h-4 w-4" />
                    Gerar perguntas
                  </Button>
                )}
                {d.agentProfileId === agent.id && (
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon"
                    aria-label={`Remover ${d.title}`}
                    onClick={() => remove.mutate(d.id)}
                  >
                    <Trash2 className="h-4 w-4" />
                  </Button>
                )}
              </li>
            ))}
          </ul>
        )}
      </Section>

      <Section
        title={`Perguntas sem resposta (${open.length})`}
        description="Últimos 90 dias. A resposta entra na base de conhecimento."
      >
        {open.length === 0 ? (
          <p className="text-sm text-muted-foreground">Nenhuma pergunta pendente.</p>
        ) : (
          open.map((q) => (
            <div key={q.id} className="space-y-2 rounded-lg border p-3">
              <p className="text-sm font-medium">{q.questionText}</p>
              <div className="flex gap-2">
                <Input
                  placeholder="Resposta"
                  value={answers[q.id] ?? ""}
                  onChange={(e) => setAnswers({ ...answers, [q.id]: e.target.value })}
                />
                <Button
                  type="button"
                  disabled={!answers[q.id]?.trim() || answer.isPending}
                  onClick={() => answer.mutate({ id: q.id, answer: answers[q.id] })}
                >
                  Responder
                </Button>
              </div>
            </div>
          ))
        )}
      </Section>

      <FaqGeneratorDialog
        document={faqSource}
        open={faqSource != null}
        onOpenChange={(v) => !v && setFaqSource(null)}
      />
    </div>
  );
}
