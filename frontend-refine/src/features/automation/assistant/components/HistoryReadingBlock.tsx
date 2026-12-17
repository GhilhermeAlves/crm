"use client";

import { useState } from "react";
import { Loader2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/textarea";
import {
  useAssistantHistory,
  useAuthorizeHistory,
  useDecideSuggestion,
} from "../hooks/useAssistant";
import { cost, dateTime, money } from "../lib/format";
import type { HistorySuggestion } from "../types/assistant.types";
import { Block, Empty } from "./Block";
import { QueryState } from "./QueryState";

/** Leitura autorizada de conversas antigas (LGPD) e aprovação das sugestões, uma a uma. */
export function HistoryReadingBlock() {
  const query = useAssistantHistory(true);
  const authorize = useAuthorizeHistory();
  const history = query.data;
  const last = history?.consents[0];

  return (
    <Block
      title="Conversas antigas"
      description="O assistente aprende com atendimentos já feitos, só com a sua autorização."
    >
      <QueryState query={query} />
      {history && (
        <>
          <ul className="list-disc space-y-1 pl-4 text-sm text-muted-foreground">
            <li>
              Lê uma amostra de até 10 conversas dos últimos {history.sampleDays} dias. Agora há{" "}
              {history.conversations} na amostra.
            </li>
            <li>Base legal: LGPD, art. 7º, IX (legítimo interesse).</li>
            <li>
              Nome, telefone, documento e e-mail são trocados antes do envio ao provedor de IA. Um
              nome citado no meio da frase pode escapar.
            </li>
            <li>O texto das conversas não é guardado. Nada entra na base sem a sua aprovação.</li>
          </ul>
          <p className="text-sm">
            Custo estimado:{" "}
            <span className="font-semibold">
              {history.estimatedCostBrl == null
                ? "sem preço cadastrado para o modelo"
                : cost(history.estimatedCostBrl)}
            </span>
            {history.creditBrl != null && (
              <span className="text-muted-foreground">
                {" "}
                · crédito disponível: {money(history.creditBrl)}
              </span>
            )}
          </p>
          <Button
            onClick={() => authorize.mutate()}
            disabled={authorize.isPending || !history.enoughCredit || history.conversations === 0}
          >
            {authorize.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
            {authorize.isPending ? "Lendo as conversas…" : "Autorizar a leitura"}
          </Button>
          {!history.enoughCredit && (
            <p className="text-sm text-destructive">
              O crédito de IA não cobre esta leitura. Recarregue a carteira de IA para autorizar.
            </p>
          )}
          {history.conversations === 0 && <Empty>Não há conversas recentes para ler.</Empty>}
          {last && (
            <p className="text-xs text-muted-foreground">
              Última autorização: {last.userName ?? "usuário removido"}, {dateTime(last.createdAt)}
              {last.status === "FAILED"
                ? " — a leitura falhou."
                : ` — ${last.conversationsRead} conversas lidas.`}
            </p>
          )}
          {history.suggestions.map((suggestion) => (
            <Suggestion key={suggestion.id} suggestion={suggestion} />
          ))}
        </>
      )}
    </Block>
  );
}

function Suggestion({ suggestion }: { suggestion: HistorySuggestion }) {
  const decide = useDecideSuggestion();
  const [answer, setAnswer] = useState(suggestion.answer);
  return (
    <div className="w-full space-y-2 rounded-md border p-3">
      <p className="text-sm font-medium">{suggestion.question}</p>
      <Textarea
        value={answer}
        onChange={(e) => setAnswer(e.target.value)}
        rows={3}
        maxLength={4000}
        aria-label={`Resposta para: ${suggestion.question}`}
      />
      <div className="flex gap-2">
        <Button
          size="sm"
          disabled={decide.isPending || !answer.trim()}
          onClick={() => decide.mutate({ id: suggestion.id, approve: true, answer })}
        >
          Aprovar
        </Button>
        <Button
          size="sm"
          variant="outline"
          disabled={decide.isPending}
          onClick={() => decide.mutate({ id: suggestion.id, approve: false })}
        >
          Recusar
        </Button>
      </div>
    </div>
  );
}
