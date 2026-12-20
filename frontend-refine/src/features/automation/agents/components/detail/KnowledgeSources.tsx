import { BookOpen } from "lucide-react";
import type { KnowledgeSource } from "../../types/agents.types";

/**
 * Trechos da base de conhecimento que foram para o prompt da resposta do teste. Mostra o que a IA leu
 * para responder; sem trechos, avisa que a base não tinha nada sobre a pergunta.
 */
export function KnowledgeSources({ sources }: { sources?: KnowledgeSource[] | null }) {
  const list = sources ?? [];
  if (list.length === 0) {
    return (
      <p className="flex items-center gap-1 text-xs text-muted-foreground">
        <BookOpen className="h-3 w-3" aria-hidden />
        Nenhum trecho da base de conhecimento foi usado.
      </p>
    );
  }
  return (
    <details className="text-xs text-muted-foreground">
      <summary className="flex cursor-pointer list-none items-center gap-1 hover:text-foreground">
        <BookOpen className="h-3 w-3" aria-hidden />
        Base consultada: {list.length} {list.length === 1 ? "trecho" : "trechos"}
      </summary>
      <ol className="mt-2 space-y-2">
        {list.map((s, i) => (
          <li key={i} className="rounded border bg-background p-2">
            <p className="font-medium text-foreground">{s.title}</p>
            <p className="mt-1 max-h-32 overflow-auto whitespace-pre-wrap">{s.content}</p>
          </li>
        ))}
      </ol>
    </details>
  );
}
