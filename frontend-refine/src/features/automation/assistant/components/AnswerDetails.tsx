"use client";

import { useState } from "react";
import Link from "next/link";
import { ThumbsDown, ThumbsUp } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ROUTES } from "@/lib/constants";
import { cn } from "@/lib/utils";
import type { AiMessage, AiMessageSource } from "@/features/automation/ai/types/ai.types";
import { useMessageFeedback } from "../hooks/useAssistant";
import { cost } from "../lib/format";
import { HowWeCount } from "./HowWeCount";

const SOURCES: Record<AiMessageSource, { title: string; text: string; link: [string, string] }> = {
  TASK_COUNT: {
    title: "Tarefas abertas",
    text:
      "o mesmo que a tela de Tarefas mostra para toda a equipe. Atrasada é a que passou do prazo " +
      "sem prioridade alta; a de prioridade alta conta só como priorizada, mesmo vencida. " +
      "A contagem vai até 500 tarefas.",
    link: ["Abrir tarefas", ROUTES.TASKS],
  },
  TASK_LIST: {
    title: "Tarefas uma por uma",
    text:
      "pessoa responsável (ou sem responsável), cliente vinculado, data de criação e dias de " +
      "atraso, do prazo mais antigo para o mais novo. São listadas até 50.",
    link: ["Abrir tarefas", ROUTES.TASKS],
  },
  WAITING: {
    title: "Clientes esperando",
    text:
      "conversas abertas em que a última mensagem é do cliente, da espera mais antiga para a mais " +
      "recente. Grupos, conversas adiadas e contatos ignorados ficam de fora, e entram só as " +
      "conversas que você pode ver.",
    link: ["Abrir conversas", ROUTES.INBOX],
  },
  STALE_DEALS: {
    title: "Negócios parados",
    text:
      "negócios em aberto na mesma etapa além do prazo da etapa ou do funil (7 dias quando " +
      "nenhum foi definido).",
    link: ["Ver negócios", ROUTES.PIPELINE],
  },
};

/** Rodapé da resposta: custo, como os números foram contados, atalhos e avaliação. */
export function AnswerDetails({ message }: { message: AiMessage }) {
  const feedback = useMessageFeedback();
  const [value, setValue] = useState(message.feedback ?? null);
  const sources = (message.sources ?? []).map((key) => SOURCES[key]).filter(Boolean);
  const links = new Map(sources.map((source) => source.link));

  const rate = (next: "LIKE" | "DISLIKE") => {
    const previous = value;
    const chosen = previous === next ? null : next;
    setValue(chosen);
    feedback.mutate({ id: message.id, value: chosen }, { onError: () => setValue(previous) });
  };

  return (
    <div className="mt-3 w-full space-y-2 border-t pt-2">
      <HowWeCount items={sources} />
      <div className="flex w-full flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted-foreground">
        {Array.from(links).map(([label, href]) => (
          <Link key={label} href={href} className="font-medium text-primary hover:underline">
            {label}
          </Link>
        ))}
        {message.costBrl != null && <span>{cost(message.costBrl)} do crédito de IA</span>}
        <span className="ml-auto flex items-center">
          {(["LIKE", "DISLIKE"] as const).map((option) => {
            const Icon = option === "LIKE" ? ThumbsUp : ThumbsDown;
            return (
              <Button
                key={option}
                type="button"
                variant="ghost"
                size="icon"
                className={cn("h-7 w-7", value === option && "text-primary")}
                aria-label={option === "LIKE" ? "Gostei da resposta" : "Não gostei da resposta"}
                aria-pressed={value === option}
                disabled={feedback.isPending}
                onClick={() => rate(option)}
              >
                <Icon className="h-3.5 w-3.5" />
              </Button>
            );
          })}
        </span>
      </div>
    </div>
  );
}
