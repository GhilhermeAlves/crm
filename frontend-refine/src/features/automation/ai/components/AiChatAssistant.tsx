"use client";

import {
  Fragment,
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  type FormEvent,
  type ReactNode,
} from "react";
import { useQueryClient } from "@tanstack/react-query";
import {
  BrainCircuit,
  FileText,
  Loader2,
  Paperclip,
  Plus,
  RotateCcw,
  Search,
  Send,
  ShieldCheck,
  X,
} from "lucide-react";
import { toast } from "sonner";
import { LionIcon } from "@/components/brand/LionIcon";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Textarea } from "@/components/ui/textarea";
import { Input } from "@/components/ui/input";
import { ScrollArea } from "@/components/ui/scroll-area";
import { Card, CardContent } from "@/components/ui/card";
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from "@/components/ui/tooltip";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import {
  useAiAnalyze,
  useAiChat,
  useAiConversationActions,
  useAiConversationMessages,
  useAiConversations,
  useAiPermissions,
  useGenerateDailyReport,
} from "../hooks/useAi";
import { useAiContext, useAiScreenContext } from "../hooks/useAiContext";
import { aiAnalysisErrorMessage, aiErrorMessage } from "../services/ai.service";
import { AiActionProposalCard } from "./AiActionProposalCard";
import { AiAnalysisCard } from "./AiAnalysisCard";
import { AiMessageBubble } from "./AiMessageBubble";
import { AiFileSaveActions } from "./AiFileSaveActions";
import { AiConversationList } from "./AiConversationList";
import type { AiAnalysisResponse, AiChatRequest, AiChatRole, AiChatState } from "../types/ai.types";

type UiMessage = {
  key: string;
  role: AiChatRole;
  content: string;
  error?: boolean;
  pending?: boolean;
  /** Arquivo enviado nesta conversa (só enquanto a tela está aberta), para salvar depois. */
  file?: File;
};

/**
 * Assistente de IA (AI-04). Integra o chat com o histórico de conversas, o
 * contexto da página atual e o contrato POST /api/v1/ai/chat do backend.
 * Estados de UX: idle → sending → processing → success/error (AI-04 §12-13).
 * Não permite múltiplos envios simultâneos enquanto a requisição processa.
 *
 * <p>{@code embedded} indica que o componente está dentro de um contêiner já
 * dimensionado (ex.: painel flutuante do launcher): nesse caso o chat ocupa
 * 100% da altura/área disponível e os controles de navegação (histórico,
 * cabeçalho com a nova conversa) são ocultados para caber no painel.</p>
 */
type AiChatAssistantProps = {
  embedded?: boolean;
  /** Texto pré-preenchido no campo (ex.: "Perguntar ao assistente" de um insight). */
  draft?: { text: string; nonce: number } | null;
  /** Conteúdo fixo no rodapé da sidebar (ex.: carteira de IA). */
  sidebarFooter?: ReactNode;
  /** Mostra o atalho "Relatório do dia" na sidebar. */
  showDailyReportShortcut?: boolean;
};

export function AiChatAssistant({
  embedded = false,
  draft = null,
  sidebarFooter,
  showDailyReportShortcut = false,
}: AiChatAssistantProps = {}) {
  const { user } = useAuth();
  const { canChat } = useAiPermissions();
  const context = useAiContext();
  const screenContext = useAiScreenContext();

  const [conversationId, setConversationId] = useState<string | null>(null);
  const [selectedConversationId, setSelectedConversationId] = useState<string | null>(null);
  const [uiMessages, setUiMessages] = useState<UiMessage[]>([]);
  const [input, setInput] = useState("");
  const [chatState, setChatState] = useState<AiChatState>("idle");
  const bottomRef = useRef<HTMLDivElement>(null);
  const fileRef = useRef<HTMLInputElement>(null);
  const [attachment, setAttachment] = useState<File | null>(null);
  const lastSeededRef = useRef<string | null>(null);
  const [search, setSearch] = useState("");
  const dailyReport = useGenerateDailyReport();

  const enabled = !!user?.companyId && canChat;
  const chatMutation = useAiChat();
  const analyzeMutation = useAiAnalyze();
  const queryClient = useQueryClient();
  const processing = chatMutation.isPending;
  const analyzing = analyzeMutation.isPending;

  const [analysis, setAnalysis] = useState<AiAnalysisResponse | null>(null);
  const [analysisError, setAnalysisError] = useState<string | null>(null);
  /** Última requisição que falhou, para o botão "Tentar de novo". */
  const [retry, setRetry] = useState<{
    request: AiChatRequest;
    file: File | null;
    errorKey: string;
  } | null>(null);

  const { data: conversations = [], isLoading: conversationsLoading } = useAiConversations(enabled);
  const { data: historyMessages, isLoading: historyLoading } = useAiConversationMessages(
    selectedConversationId,
    enabled,
  );
  const { data: conversationActions = [] } = useAiConversationActions(
    selectedConversationId,
    enabled,
  );

  useEffect(() => {
    if (selectedConversationId === null) {
      lastSeededRef.current = null;
      return;
    }
    if (historyLoading) {
      return;
    }
    if (historyMessages && lastSeededRef.current !== selectedConversationId) {
      lastSeededRef.current = selectedConversationId;
      setUiMessages(historyMessages.map((m) => ({ key: m.id, role: m.role, content: m.content })));
    }
  }, [selectedConversationId, historyLoading, historyMessages]);

  useEffect(() => {
    if (draft?.text) setInput(draft.text);
  }, [draft]);

  const filteredConversations = useMemo(() => {
    const term = search.trim().toLowerCase();
    if (!term) return conversations;
    return conversations.filter((c) => (c.title ?? "").toLowerCase().includes(term));
  }, [conversations, search]);

  useEffect(() => {
    bottomRef.current?.scrollIntoView?.({ behavior: "smooth" });
  }, [uiMessages]);

  const startNewConversation = useCallback(() => {
    setConversationId(null);
    setSelectedConversationId(null);
    lastSeededRef.current = null;
    setUiMessages([]);
    setChatState("idle");
  }, []);

  const selectConversation = useCallback((id: string) => {
    setSelectedConversationId(id);
    setConversationId(id);
    setChatState("idle");
  }, []);

  const sendMessage = useCallback(
    (event: FormEvent) => {
      event.preventDefault();
      const trimmed = input.trim();
      const file = attachment;
      if ((!trimmed && !file) || processing) {
        return;
      }
      const userKey = `user-${Date.now()}`;
      const pendingKey = `assistant-${Date.now() + 1}`;
      setUiMessages((prev) => [
        ...prev,
        {
          key: userKey,
          role: "user",
          content: file ? `${trimmed}\n\n[Arquivo: ${file.name}]` : trimmed,
        },
        { key: pendingKey, role: "assistant", content: "", pending: true },
      ]);
      setInput("");
      setAttachment(null);
      setChatState("processing");
      setRetry(null);

      const request: AiChatRequest = {
        message: trimmed,
        conversationId,
        context: context ?? screenContext,
        ...(file ? { file } : {}),
      };

      chatMutation.mutate(request, {
        onSuccess: (res) => {
          setConversationId(res.conversationId);
          setSelectedConversationId(res.conversationId);
          setChatState("success");
          setRetry(null);
          queryClient.invalidateQueries({
            queryKey: ["ai", "conversations", res.conversationId, "actions"],
          });
          setUiMessages((prev) =>
            prev.map((m) =>
              m.key === pendingKey
                ? {
                    key: `answer-${res.conversationId}-${Date.now()}`,
                    role: "assistant",
                    content: res.message,
                    file: file ?? undefined,
                  }
                : m,
            ),
          );
        },
        onError: (error: Error) => {
          setChatState("error");
          const errorKey = `error-${Date.now()}`;
          setUiMessages((prev) =>
            prev.map((m) =>
              m.key === pendingKey
                ? {
                    key: errorKey,
                    role: "assistant",
                    content: aiErrorMessage(error),
                    error: true,
                  }
                : m,
            ),
          );
          setRetry({ request, file, errorKey });
        },
      });
    },
    [
      chatMutation,
      context,
      screenContext,
      conversationId,
      input,
      attachment,
      processing,
      queryClient,
    ],
  );

  const retrySend = useCallback(() => {
    if (!retry || processing) return;
    const { request, file, errorKey } = retry;
    setChatState("processing");
    setUiMessages((prev) =>
      prev.map((m) =>
        m.key === errorKey ? { key: errorKey, role: "assistant", content: "", pending: true } : m,
      ),
    );
    chatMutation.mutate(request, {
      onSuccess: (res) => {
        setConversationId(res.conversationId);
        setSelectedConversationId(res.conversationId);
        setChatState("success");
        setRetry(null);
        queryClient.invalidateQueries({
          queryKey: ["ai", "conversations", res.conversationId, "actions"],
        });
        setUiMessages((prev) =>
          prev.map((m) =>
            m.key === errorKey
              ? {
                  key: `answer-${res.conversationId}-${Date.now()}`,
                  role: "assistant",
                  content: res.message,
                  file: file ?? undefined,
                }
              : m,
          ),
        );
      },
      onError: (error: Error) => {
        setChatState("error");
        setUiMessages((prev) =>
          prev.map((m) =>
            m.key === errorKey
              ? { key: errorKey, role: "assistant", content: aiErrorMessage(error), error: true }
              : m,
          ),
        );
      },
    });
  }, [retry, processing, chatMutation, queryClient]);

  const openDailyReport = useCallback(() => {
    if (dailyReport.isPending) return;
    dailyReport.mutate(undefined, {
      onSuccess: (res) => {
        lastSeededRef.current = null;
        setSelectedConversationId(res.conversationId);
        setConversationId(res.conversationId);
        setChatState("success");
      },
    });
  }, [dailyReport]);

  const runAnalysis = useCallback(() => {
    if (analyzing || !context) {
      return;
    }
    setAnalysis(null);
    setAnalysisError(null);
    analyzeMutation.mutate(
      { question: "Analise este registro e sugira próximas ações.", context },
      {
        onSuccess: (res) => {
          setAnalysis(res);
          setAnalysisError(null);
        },
        onError: (err: Error) => {
          setAnalysis(null);
          setAnalysisError(aiAnalysisErrorMessage(err));
        },
      },
    );
  }, [analyzing, analyzeMutation, context]);

  if (!enabled) {
    return (
      <Card className="mx-auto mt-10 max-w-lg">
        <CardContent className="flex flex-col items-center gap-3 py-12 text-center">
          <LionIcon className="h-10 w-10 text-muted-foreground" />
          <p className="font-semibold">Léo indisponível</p>
          <p className="text-sm text-muted-foreground">
            Você não tem permissão para usar o assistente Léo ({`ai:chat`}). Contate um
            administrador se acredita que isso é um erro.
          </p>
        </CardContent>
      </Card>
    );
  }

  return (
    <div
      className={cn(
        "flex flex-col",
        embedded ? "h-full min-h-0" : "h-[calc(100dvh-8rem)] gap-4 lg:flex-row",
      )}
    >
      {/* Histórico - desktop */}
      {!embedded && (
        <aside className="hidden w-72 shrink-0 flex-col overflow-hidden rounded-lg border bg-card lg:flex">
          {showDailyReportShortcut && (
            <div className="border-b p-3">
              <Button
                variant="secondary"
                size="sm"
                className="w-full justify-start"
                onClick={openDailyReport}
                disabled={dailyReport.isPending}
              >
                {dailyReport.isPending ? (
                  <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                ) : (
                  <FileText className="mr-2 h-4 w-4" />
                )}
                Relatório do dia
              </Button>
            </div>
          )}
          <div className="relative border-b p-3">
            <Search className="pointer-events-none absolute left-5 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground" />
            <Input
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Buscar conversas"
              aria-label="Buscar conversas"
              className="h-8 pl-8"
            />
          </div>
          <div className="min-h-0 flex-1">
            <AiConversationList
              conversations={filteredConversations}
              selectedId={selectedConversationId}
              loading={conversationsLoading}
              onSelect={selectConversation}
              onNewConversation={startNewConversation}
            />
          </div>
          {sidebarFooter && <div className="border-t p-3">{sidebarFooter}</div>}
        </aside>
      )}

      {/* Histórico - mobile */}
      {!embedded && (
        <div className="flex flex-col gap-2 lg:hidden">
          <div className="flex items-center justify-between gap-2">
            <p className="text-sm font-semibold">Conversas</p>
            <Button variant="outline" size="sm" onClick={startNewConversation}>
              <Plus className="mr-1 h-4 w-4" />
              Nova conversa
            </Button>
          </div>
          <ScrollArea className="max-h-28">
            <div className="flex gap-2 pb-1">
              {conversations.map((conversation) => {
                const active = conversation.id === selectedConversationId;
                return (
                  <button
                    key={conversation.id}
                    type="button"
                    onClick={() => selectConversation(conversation.id)}
                    className={cn(
                      "shrink-0 rounded-full border px-3 py-1 text-xs transition-colors",
                      active
                        ? "border-primary bg-primary text-primary-foreground"
                        : "bg-card hover:bg-accent",
                    )}
                  >
                    {conversation.title || "Conversa"}
                  </button>
                );
              })}
            </div>
          </ScrollArea>
        </div>
      )}

      {/* Área do chat */}
      <Card className="flex min-h-0 flex-1 flex-col overflow-hidden">
        <div className="flex items-center justify-between gap-2 border-b px-3 py-3 sm:px-4">
          <div className="flex min-w-0 items-center gap-2">
            <LionIcon className="h-5 w-5 text-primary" />
            <div>
              <p className="flex items-center gap-2 font-semibold leading-tight">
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
          <div className="flex shrink-0 items-center gap-2">
            {!embedded && (
              <TooltipProvider delayDuration={200}>
                <Tooltip>
                  <TooltipTrigger asChild>
                    <Button
                      variant="outline"
                      size="sm"
                      onClick={runAnalysis}
                      disabled={analyzing || !context}
                      aria-label={
                        context
                          ? "Analisar o registro atual"
                          : "Analisar o registro atual (nenhum registro em foco)"
                      }
                    >
                      {analyzing ? (
                        <Loader2 className="mr-1 h-4 w-4 animate-spin" />
                      ) : (
                        <BrainCircuit className="h-4 w-4 sm:mr-1" />
                      )}
                      <span className="hidden sm:inline">Analisar</span>
                    </Button>
                  </TooltipTrigger>
                  {!context && (
                    <TooltipContent>
                      Nenhum registro em foco. Abra uma tela de registro para analisar.
                    </TooltipContent>
                  )}
                </Tooltip>
              </TooltipProvider>
            )}
            {!embedded && (
              <Button
                variant="outline"
                size="sm"
                onClick={startNewConversation}
                aria-label="Nova conversa"
                title="Nova conversa"
              >
                <Plus className="h-4 w-4 sm:mr-1" />
                <span className="hidden sm:inline">Nova conversa</span>
              </Button>
            )}
          </div>
        </div>

        {/* Rolagem nativa: o ScrollArea do Radix não rola quando a altura vem de flex-1. */}
        <div className="min-h-0 flex-1 overflow-y-auto" data-testid="ai-chat-messages">
          <div className="space-y-3 p-4">
            {uiMessages.length === 0 && (
              <p className="py-10 text-center text-sm text-muted-foreground">
                {selectedConversationId
                  ? "Carregando conversa..."
                  : "Olá! Pergunte sobre seus clientes, oportunidades, contatos e atividades do CRM."}
              </p>
            )}
            {uiMessages.map((message) => (
              <Fragment key={message.key}>
                <AiMessageBubble
                  role={message.role}
                  content={message.content}
                  error={message.error}
                  pending={message.pending}
                />
                {message.file && <AiFileSaveActions file={message.file} />}
                {message.error && retry?.errorKey === message.key && (
                  <div className="flex justify-start">
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={retrySend}
                      disabled={processing}
                    >
                      <RotateCcw className="mr-1 h-3.5 w-3.5" />
                      Tentar de novo
                    </Button>
                  </div>
                )}
              </Fragment>
            ))}
            {conversationActions.length > 0 && (
              <div className="space-y-2 pt-1" aria-label="Acoes do assistente">
                <p className="rounded-md border border-amber-300 bg-amber-50 px-3 py-2 text-xs text-amber-900 dark:border-amber-700 dark:bg-amber-950/40 dark:text-amber-200">
                  Confira os dados antes de confirmar: o Léo executa a ação com as suas permissões.
                </p>
                {conversationActions.map((action) => (
                  <AiActionProposalCard key={action.id} action={action} />
                ))}
              </div>
            )}
            {(analyzing || analysis || analysisError) && (
              <div className="pt-1">
                <AiAnalysisCard analysis={analysis} loading={analyzing} error={analysisError} />
              </div>
            )}
            <div ref={bottomRef} />
          </div>
        </div>

        <form onSubmit={sendMessage} className="border-t p-3">
          {attachment && (
            <div className="mb-2 flex items-center gap-2 rounded-md border bg-muted/50 px-2 py-1 text-xs">
              <Paperclip className="h-3.5 w-3.5 shrink-0" />
              <span className="min-w-0 flex-1 truncate">{attachment.name}</span>
              <button
                type="button"
                aria-label="Remover arquivo"
                className="rounded p-0.5 hover:bg-muted"
                onClick={() => setAttachment(null)}
              >
                <X className="h-3.5 w-3.5" />
              </button>
            </div>
          )}
          <div className="flex items-end gap-2">
            <input
              ref={fileRef}
              type="file"
              accept="application/pdf,image/jpeg,image/png,image/webp"
              className="hidden"
              aria-label="Arquivo para o Léo"
              onChange={(e) => {
                const picked = e.target.files?.[0];
                e.target.value = "";
                if (!picked) return;
                if (picked.size > 10 * 1024 * 1024) {
                  toast.error("O arquivo passa de 10 MB.");
                  return;
                }
                setAttachment(picked);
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
              onChange={(e) => setInput(e.target.value)}
              rows={1}
              placeholder="Digite sua mensagem para o Léo..."
              className="max-h-40 min-h-10 flex-1 resize-none py-2 leading-6"
              onKeyDown={(e) => {
                if (e.key === "Enter" && !e.shiftKey) {
                  e.preventDefault();
                  sendMessage(e);
                }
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
          {processing && (
            <p className="mt-2 flex items-center gap-2 text-xs text-muted-foreground">
              <LionIcon className="h-3.5 w-3.5 animate-pulse" />
              IA está analisando... Consultando dados do CRM quando necessário.
            </p>
          )}
        </form>
      </Card>
    </div>
  );
}
