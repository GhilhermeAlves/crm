"use client";

import { Fragment, useEffect, useRef, type ReactNode } from "react";
import { RotateCcw } from "lucide-react";
import { Button } from "@/components/ui/button";
import type { AiChatSession, UiMessage } from "../hooks/useAiChatSession";
import { AiActionProposalCard } from "./AiActionProposalCard";
import { AiFileSaveActions } from "./AiFileSaveActions";
import { AiMessageBubble } from "./AiMessageBubble";

type Props = {
  session: AiChatSession;
  /** Mostrado enquanto não há mensagens. */
  empty: ReactNode;
  /** Mensagens até as bordas da área (tela cheia). */
  wide?: boolean;
  /** Rodapé de cada resposta gravada (custo, apuração, avaliação). */
  details?: (message: UiMessage) => ReactNode;
  children?: ReactNode;
};

/** Mensagens, propostas para confirmar e nova tentativa. Rola por dentro. */
export function AiChatMessages({ session, empty, wide = false, details, children }: Props) {
  const bottomRef = useRef<HTMLDivElement>(null);
  const { messages, actions } = session;

  useEffect(() => {
    bottomRef.current?.scrollIntoView?.({ behavior: "smooth" });
  }, [messages]);

  return (
    // Rolagem nativa: o ScrollArea do Radix não rola quando a altura vem de flex-1.
    <div className="min-h-0 w-full flex-1 overflow-y-auto" data-testid="ai-chat-messages">
      <div className="w-full space-y-3 p-4">
        {messages.length === 0 &&
          (session.loadingHistory ? (
            <p className="py-10 text-center text-sm text-muted-foreground">
              Carregando conversa...
            </p>
          ) : session.historyFailed ? (
            <p className="py-10 text-center text-sm text-muted-foreground">
              Não foi possível abrir esta conversa. Ela pode ter sido removida ou ser de outra
              pessoa.
            </p>
          ) : (
            empty
          ))}
        {messages.map((message) => (
          <Fragment key={message.key}>
            <AiMessageBubble
              role={message.role}
              content={message.content}
              error={message.error}
              pending={message.pending}
              wide={wide}
            >
              {message.saved && message.role === "assistant" && details?.(message)}
            </AiMessageBubble>
            {message.file && <AiFileSaveActions file={message.file} />}
            {message.error && session.retryKey === message.key && (
              <div className="flex justify-start">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={session.retry}
                  disabled={session.processing}
                >
                  <RotateCcw className="mr-1 h-3.5 w-3.5" />
                  Tentar de novo
                </Button>
              </div>
            )}
          </Fragment>
        ))}
        {actions.length > 0 && (
          <div className="space-y-2 pt-1" aria-label="Ações do assistente">
            <p className="rounded-md border border-amber-300 bg-amber-50 px-3 py-2 text-xs text-amber-900 dark:border-amber-700 dark:bg-amber-950/40 dark:text-amber-200">
              Confira os dados antes de confirmar: a ação é executada com as suas permissões.
            </p>
            {actions.map((action) => (
              <AiActionProposalCard key={action.id} action={action} />
            ))}
          </div>
        )}
        {children}
        <div ref={bottomRef} />
      </div>
    </div>
  );
}
