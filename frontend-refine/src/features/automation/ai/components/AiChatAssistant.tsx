"use client";

import { useCallback, useRef, useState } from "react";
import { BrainCircuit, Loader2, Paperclip, Send, ShieldCheck } from "lucide-react";
import { LionIcon } from "@/components/brand/LionIcon";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Textarea } from "@/components/ui/textarea";
import { useAiAnalyze } from "../hooks/useAi";
import { useAiChatSession } from "../hooks/useAiChatSession";
import { aiAnalysisErrorMessage } from "../services/ai.service";
import type { AiAnalysisResponse } from "../types/ai.types";
import { AiAnalysisCard } from "./AiAnalysisCard";
import { AiAttachmentChip } from "./AiAttachmentChip";
import { AiChatMessages } from "./AiChatMessages";

/**
 * Chat do Léo no painel flutuante (AI-04): ocupa toda a área do contêiner. A tela cheia é o
 * Assistente da conta ({@code /assistente}), com a mesma conversa e o mesmo histórico.
 */
export function AiChatAssistant() {
  const session = useAiChatSession();
  const fileRef = useRef<HTMLInputElement>(null);
  const { context, processing, attachment, input } = session;

  const analyze = useAiAnalyze();
  const analyzing = analyze.isPending;
  const [analysis, setAnalysis] = useState<AiAnalysisResponse | null>(null);
  const [analysisError, setAnalysisError] = useState<string | null>(null);

  const runAnalysis = useCallback(() => {
    if (analyzing || !context) return;
    setAnalysis(null);
    setAnalysisError(null);
    analyze.mutate(
      { question: "Analise este registro e sugira próximas ações.", context },
      {
        onSuccess: (res) => setAnalysis(res),
        onError: (err: Error) => setAnalysisError(aiAnalysisErrorMessage(err)),
      },
    );
  }, [analyzing, analyze, context]);

  if (!session.enabled) {
    return (
      <div className="flex flex-col items-center gap-3 p-6 py-12 text-center">
        <LionIcon className="h-10 w-10 text-muted-foreground" />
        <p className="font-semibold">Léo indisponível</p>
        <p className="text-sm text-muted-foreground">
          Você não tem permissão para usar o assistente Léo ({`ai:chat`}). Contate um administrador
          se acredita que isso é um erro.
        </p>
      </div>
    );
  }

  return (
    <div className="flex h-full min-h-0 flex-col overflow-hidden">
      <div className="flex items-center justify-between gap-2 border-b px-3 py-3">
        <div className="flex min-w-0 items-center gap-2">
          <LionIcon className="h-5 w-5 shrink-0 text-primary" />
          <div className="min-w-0">
            <p className="flex flex-wrap items-center gap-2 font-semibold leading-tight">
              Léo
              <Badge variant="outline" className="gap-1 text-[10px] font-normal">
                <ShieldCheck className="h-3 w-3" />
                Age com as suas permissões
              </Badge>
            </p>
            {context && (
              <p className="truncate text-xs text-muted-foreground">
                {`${context.screen} • ${context.route}`}
              </p>
            )}
          </div>
        </div>
        {context && (
          <Button
            variant="outline"
            size="sm"
            onClick={runAnalysis}
            disabled={analyzing}
            aria-label="Analisar o registro atual"
            title="Analisar o registro atual"
          >
            {analyzing ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : (
              <BrainCircuit className="h-4 w-4" />
            )}
          </Button>
        )}
      </div>

      <AiChatMessages
        session={session}
        empty={
          <p className="py-10 text-center text-sm text-muted-foreground">
            Olá! Pergunte sobre seus clientes, oportunidades, contatos e atividades do CRM.
          </p>
        }
      >
        {(analyzing || analysis || analysisError) && (
          <div className="pt-1">
            <AiAnalysisCard analysis={analysis} loading={analyzing} error={analysisError} />
          </div>
        )}
      </AiChatMessages>

      <form onSubmit={session.submit} className="border-t p-3">
        <AiAttachmentChip file={attachment} onRemove={session.removeAttachment} />
        <div className="flex items-end gap-2">
          <input
            ref={fileRef}
            type="file"
            accept="application/pdf,image/jpeg,image/png,image/webp"
            className="hidden"
            aria-label="Arquivo para o Léo"
            onChange={(e) => {
              session.attach(e.target.files?.[0]);
              e.target.value = "";
            }}
          />
          <Button
            type="button"
            size="icon"
            variant="outline"
            className="h-10 w-10 shrink-0"
            aria-label="Anexar PDF ou imagem"
            title="Anexar PDF ou imagem"
            disabled={processing}
            onClick={() => fileRef.current?.click()}
          >
            <Paperclip className="h-4 w-4" />
          </Button>
          <Textarea
            value={input}
            onChange={(e) => session.setInput(e.target.value)}
            rows={1}
            placeholder="Digite sua mensagem para o Léo..."
            className="max-h-40 min-h-10 flex-1 resize-none py-2 leading-6"
            onKeyDown={(e) => {
              if (e.key === "Enter" && !e.shiftKey) session.submit(e);
            }}
            disabled={processing}
            aria-label="Mensagem para o assistente"
          />
          <Button
            type="submit"
            size="icon"
            className="h-10 w-10 shrink-0"
            disabled={processing || (!input.trim() && !attachment)}
            aria-label="Enviar mensagem"
          >
            {processing ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : (
              <Send className="h-4 w-4" />
            )}
          </Button>
        </div>
      </form>
    </div>
  );
}
