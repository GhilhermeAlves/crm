"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { useRouter } from "next/navigation";
import {
  ArrowUp,
  FileText,
  History,
  Loader2,
  Mic,
  Paperclip,
  Plus,
  ShieldCheck,
  Sparkles,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { Input } from "@/components/ui/input";
import { Sheet, SheetContent, SheetHeader, SheetTitle } from "@/components/ui/sheet";
import { Textarea } from "@/components/ui/textarea";
import { ROUTES } from "@/lib/constants";
import { cn } from "@/lib/utils";
import { AiAttachmentChip } from "@/features/automation/ai/components/AiAttachmentChip";
import { AiChatMessages } from "@/features/automation/ai/components/AiChatMessages";
import { AiConversationList } from "@/features/automation/ai/components/AiConversationList";
import { useAiConversations, useGenerateDailyReport } from "@/features/automation/ai/hooks/useAi";
import { useAiChatSession } from "@/features/automation/ai/hooks/useAiChatSession";
import { useSpeechInput } from "../hooks/useSpeechInput";
import { AnswerDetails } from "./AnswerDetails";
import { useAssistantShell } from "./AssistantShell";

const SUGGESTIONS = [
  "Quais negócios estão parados no pipeline?",
  "Quem da equipe está com mais tarefas atrasadas?",
  "Quem da equipe está com mais conversas esperando?",
];

type Props = { conversationId?: string | null; question?: string };

/** Página da aba Conversa: recomeça em "Nova conversa" e quando chega outra pergunta pronta. */
export function AssistantConversation({ conversationId = null, question = "" }: Props) {
  const { resetKey } = useAssistantShell();
  return (
    <Conversation
      key={`${resetKey}-${conversationId}-${question}`}
      conversationId={conversationId}
      question={question}
    />
  );
}

function Conversation({ conversationId, question }: Props) {
  const router = useRouter();
  const { setLastConversation } = useAssistantShell();
  const onCreated = useCallback(
    (id: string) => {
      // Só troca o endereço: navegar remontaria a tela no meio da conversa.
      window.history.replaceState(null, "", `${ROUTES.ASSISTANT}/${id}`);
      setLastConversation(id);
    },
    [setLastConversation],
  );
  const session = useAiChatSession({ conversationId, draft: question, onCreated });
  const { input, setInput, processing, attachment } = session;

  useEffect(() => {
    if (conversationId) setLastConversation(conversationId);
  }, [conversationId, setLastConversation]);

  const fileRef = useRef<HTMLInputElement>(null);
  const speech = useSpeechInput(
    useCallback(
      (text: string) => setInput((prev) => (prev ? `${prev} ${text}` : text)),
      [setInput],
    ),
  );

  const [historyOpen, setHistoryOpen] = useState(false);
  const [search, setSearch] = useState("");
  const { data: conversations = [], isLoading } = useAiConversations(session.enabled);
  const term = search.trim().toLowerCase();
  const found = conversations.filter((c) => (c.title ?? "").toLowerCase().includes(term));

  const open = (id: string) => {
    setHistoryOpen(false);
    router.push(`${ROUTES.ASSISTANT}/${id}`);
  };
  const dailyReport = useGenerateDailyReport();
  const lastMessage = session.messages[session.messages.length - 1];
  const canSuggest = !processing && !session.loadingHistory && !lastMessage?.pending;

  return (
    <div className="flex h-full min-h-0 w-full min-w-0 flex-1 flex-col overflow-hidden rounded-lg border bg-card">
      <AiChatMessages
        session={session}
        wide
        details={(message) => message.saved && <AnswerDetails message={message.saved} />}
        empty={
          <div className="flex w-full flex-col items-center gap-2 py-10 text-center">
            <Sparkles className="h-8 w-8 text-primary" />
            <p className="text-lg font-semibold">O que você quer saber da sua conta?</p>
            <p className="text-sm text-muted-foreground">
              Pergunte sobre clientes, tarefas, negócios e agenda, ou peça para preparar uma ação.
            </p>
          </div>
        }
      >
        {canSuggest && (
          <section aria-label="Continue perguntando" className="w-full space-y-2 pt-2">
            <p className="text-xs font-medium text-muted-foreground">Continue perguntando</p>
            <div className="flex w-full flex-wrap gap-2">
              {SUGGESTIONS.map((suggestion) => (
                <Button
                  key={suggestion}
                  type="button"
                  variant="outline"
                  size="sm"
                  className="h-auto whitespace-normal py-1.5 text-left"
                  onClick={() => session.send(suggestion)}
                >
                  {suggestion}
                </Button>
              ))}
            </div>
          </section>
        )}
      </AiChatMessages>

      <form onSubmit={session.submit} className="w-full shrink-0 border-t p-3">
        <AiAttachmentChip file={attachment} onRemove={session.removeAttachment} />
        <div className="w-full rounded-lg border bg-background p-2 focus-within:ring-1 focus-within:ring-ring">
          <Textarea
            value={input}
            onChange={(e) => setInput(e.target.value)}
            rows={1}
            placeholder="Pergunte ou peça algo ao assistente…"
            aria-label="Mensagem para o assistente"
            className="max-h-40 min-h-10 w-full resize-none border-0 bg-transparent px-2 py-2 leading-6 shadow-none focus-visible:ring-0 focus-visible:ring-offset-0"
            disabled={processing}
            onKeyDown={(e) => {
              if (e.key === "Enter" && !e.shiftKey) session.submit(e);
            }}
          />
          <div className="flex w-full items-center gap-2">
            <input
              ref={fileRef}
              type="file"
              accept="application/pdf,image/jpeg,image/png,image/webp"
              className="hidden"
              aria-label="Arquivo para o assistente"
              onChange={(e) => {
                session.attach(e.target.files?.[0]);
                e.target.value = "";
              }}
            />
            <DropdownMenu>
              <DropdownMenuTrigger asChild>
                <Button
                  type="button"
                  size="icon"
                  variant="ghost"
                  className="h-9 w-9 shrink-0"
                  aria-label="Mais opções"
                  disabled={processing}
                >
                  <Plus className="h-4 w-4" />
                </Button>
              </DropdownMenuTrigger>
              <DropdownMenuContent align="start">
                <DropdownMenuItem onSelect={() => fileRef.current?.click()}>
                  <Paperclip className="mr-2 h-4 w-4" />
                  Anexar PDF ou imagem
                </DropdownMenuItem>
                <DropdownMenuItem
                  disabled={dailyReport.isPending}
                  onSelect={() =>
                    dailyReport.mutate(undefined, { onSuccess: (res) => open(res.conversationId) })
                  }
                >
                  <FileText className="mr-2 h-4 w-4" />
                  Gerar relatório do dia
                </DropdownMenuItem>
                <DropdownMenuItem onSelect={() => setHistoryOpen(true)}>
                  <History className="mr-2 h-4 w-4" />
                  Conversas anteriores
                </DropdownMenuItem>
              </DropdownMenuContent>
            </DropdownMenu>
            <span className="flex items-center gap-1 text-xs text-muted-foreground">
              <ShieldCheck className="h-3.5 w-3.5" />
              Age com as suas permissões
            </span>
            <div className="ml-auto flex items-center gap-1">
              <Button
                type="button"
                size="icon"
                variant="ghost"
                className={cn("h-9 w-9", speech.listening && "text-destructive")}
                aria-label={speech.listening ? "Parar de ouvir" : "Falar em vez de digitar"}
                aria-pressed={speech.listening}
                title={speech.supported ? undefined : "Este navegador não tem ditado por voz."}
                disabled={!speech.supported || processing}
                onClick={speech.toggle}
              >
                <Mic className="h-4 w-4" />
              </Button>
              <Button
                type="submit"
                size="icon"
                className="h-9 w-9"
                aria-label="Enviar mensagem"
                disabled={processing || (!input.trim() && !attachment)}
              >
                {processing ? (
                  <Loader2 className="h-4 w-4 animate-spin" />
                ) : (
                  <ArrowUp className="h-4 w-4" />
                )}
              </Button>
            </div>
          </div>
        </div>
        <p className="mt-2 text-center text-xs text-muted-foreground">
          {dailyReport.isPending
            ? "Gerando o relatório do dia…"
            : "O Assistente pode errar. Confira o resumo antes de confirmar."}
        </p>
      </form>

      <Sheet open={historyOpen} onOpenChange={setHistoryOpen}>
        <SheetContent side="left" className="flex flex-col gap-3">
          <SheetHeader>
            <SheetTitle>Conversas anteriores</SheetTitle>
          </SheetHeader>
          <Input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Buscar conversas"
            aria-label="Buscar conversas"
          />
          <div className="min-h-0 flex-1">
            <AiConversationList
              conversations={found}
              selectedId={session.conversationId}
              loading={isLoading}
              onSelect={open}
            />
          </div>
        </SheetContent>
      </Sheet>
    </div>
  );
}
