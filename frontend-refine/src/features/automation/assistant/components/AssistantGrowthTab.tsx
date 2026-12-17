"use client";

import { useAssistantGrowth } from "../hooks/useAssistant";
import { QueryState } from "./QueryState";
import { SignalCard } from "./SignalCard";

/** Aba Para crescer: sugestões tiradas dos dados da conta. */
export function AssistantGrowthTab() {
  const query = useAssistantGrowth();
  return (
    <div className="w-full min-w-0 flex-1 space-y-4">
      <h2 className="text-xl font-semibold">Para crescer</h2>
      <QueryState query={query} />
      {query.data?.length === 0 && (
        <p className="w-full rounded-lg border p-10 text-center text-sm text-muted-foreground">
          Nenhuma sugestão para a sua conta agora.
        </p>
      )}
      {!!query.data?.length && (
        <div className="grid w-full grid-cols-1 gap-4 xl:grid-cols-2">
          {query.data.map((card) => (
            <SignalCard key={card.key} card={card} />
          ))}
        </div>
      )}
    </div>
  );
}
