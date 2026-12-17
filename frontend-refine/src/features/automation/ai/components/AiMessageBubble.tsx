"use client";

import { Fragment, type ReactNode } from "react";
import Link from "next/link";
import { Paperclip, UserRound } from "lucide-react";
import { LionIcon } from "@/components/brand/LionIcon";
import { ROUTES } from "@/lib/constants";
import { cn } from "@/lib/utils";
import { Avatar, AvatarFallback } from "@/components/ui/avatar";
import type { AiChatRole } from "../types/ai.types";

const KNOWN_ROUTES = new Set<string>(Object.values(ROUTES));
const ROUTE_RE = /(^|[\s(])(\/[a-z][a-z0-9/-]*)/g;

/** Transforma rotas internas conhecidas citadas pelo Léo (ex.: /agenda) em links. */
export function linkifyRoutes(text: string): ReactNode[] {
  const nodes: ReactNode[] = [];
  let last = 0;
  for (const match of Array.from(text.matchAll(ROUTE_RE))) {
    const route = match[2].replace(/\/+$/, "");
    if (!KNOWN_ROUTES.has(route)) continue;
    const start = (match.index ?? 0) + match[1].length;
    nodes.push(text.slice(last, start));
    nodes.push(
      <Link key={start} href={route} className="font-medium underline underline-offset-2">
        {route}
      </Link>,
    );
    last = start + route.length;
  }
  nodes.push(text.slice(last));
  return nodes;
}

/** Separa a pergunta do arquivo que foi junto (o conteúdo lido não aparece na bolha). */
export function splitFileMessage(content: string): { text: string; fileName: string | null } {
  const at = content.indexOf("\n\n[Arquivo: ");
  const start = content.startsWith("[Arquivo: ") ? 0 : at < 0 ? -1 : at + 2;
  if (start < 0) return { text: content, fileName: null };
  const end = content.indexOf("]", start);
  return {
    text: content.slice(0, Math.max(at, 0)),
    fileName: content.slice(start + "[Arquivo: ".length, end < 0 ? undefined : end),
  };
}

type Props = {
  role: AiChatRole;
  content: string;
  /** Mensagem de erro amigável - nunca stack trace (AI-04 §22). */
  error?: boolean;
  /** Indicador de processamento da IA (AI-04 §13). */
  pending?: boolean;
  /** Ocupa a largura da área (tela cheia do assistente). */
  wide?: boolean;
  /** Rodapé da bolha. */
  children?: ReactNode;
};

/**
 * Bolha de mensagem do Assistente de IA. Diferencia USER (direita, cor
 * primária) de ASSISTANT (esquerda, neutra). Renderiza texto de forma segura
 * (whitespace-pre-wrap + break-words) - nunca executa HTML/markdown do LLM.
 */
export function AiMessageBubble({
  role,
  content,
  error = false,
  pending = false,
  wide = false,
  children,
}: Props) {
  const isUser = role === "user";
  const file = splitFileMessage(content);

  return (
    <div className={cn("flex items-end gap-2", isUser ? "justify-end" : "justify-start")}>
      {!isUser && (
        <Avatar className="h-7 w-7">
          <AvatarFallback className="bg-primary/10 text-primary">
            {pending ? (
              <LionIcon className="h-3.5 w-3.5 animate-pulse" />
            ) : (
              <LionIcon className="h-3.5 w-3.5" />
            )}
          </AvatarFallback>
        </Avatar>
      )}
      <div
        className={cn(
          "rounded-2xl px-4 py-2.5 text-sm shadow-sm",
          wide ? cn("min-w-0", !isUser && "flex-1") : "max-w-[85%] sm:max-w-[75%]",
          isUser
            ? "bg-primary text-primary-foreground"
            : error
              ? "border border-destructive/30 bg-destructive/5 text-destructive"
              : "bg-muted",
        )}
      >
        {pending ? (
          <span className="flex items-center gap-2 text-muted-foreground">
            <LionIcon className="h-4 w-4 animate-pulse" />
            IA está analisando...
          </span>
        ) : (
          <>
            {isUser && file.fileName && (
              <span className="mb-1 flex items-center gap-1 text-xs font-medium opacity-90">
                <Paperclip className="h-3.5 w-3.5" />
                {file.fileName}
              </span>
            )}
            <p className="whitespace-pre-wrap break-words">
              {isUser
                ? file.text
                : linkifyRoutes(content).map((node, i) => <Fragment key={i}>{node}</Fragment>)}
            </p>
            {children}
          </>
        )}
      </div>
      {isUser && (
        <Avatar className="h-7 w-7">
          <AvatarFallback className="bg-primary text-primary-foreground">
            <UserRound className="h-3.5 w-3.5" />
          </AvatarFallback>
        </Avatar>
      )}
    </div>
  );
}
