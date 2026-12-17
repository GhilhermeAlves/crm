"use client";

import Link from "next/link";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { useDismissItem } from "../hooks/useAssistant";
import { askRoute } from "../lib/format";
import type { AssistantCard } from "../types/assistant.types";

/** Sinal ou sugestão, com a ação, a pergunta pronta e as duas formas de esconder. */
export function SignalCard({ card }: { card: AssistantCard }) {
  const dismiss = useDismissItem();
  return (
    <Card className="flex w-full flex-col">
      <CardHeader>
        <CardTitle className="text-base">{card.title}</CardTitle>
        <CardDescription>{card.description}</CardDescription>
      </CardHeader>
      <CardContent className="mt-auto flex flex-wrap gap-2">
        <Button asChild size="sm">
          <Link href={card.actionRoute}>{card.actionLabel}</Link>
        </Button>
        <Button asChild size="sm" variant="outline">
          <Link href={askRoute(card.question)}>Perguntar ao assistente</Link>
        </Button>
        <Button
          size="sm"
          variant="ghost"
          disabled={dismiss.isPending}
          onClick={() => dismiss.mutate({ key: card.key, kind: "SNOOZE" })}
        >
          Agora não
        </Button>
        <Button
          size="sm"
          variant="ghost"
          disabled={dismiss.isPending}
          onClick={() => dismiss.mutate({ key: card.key, kind: "MUTE" })}
        >
          Não sugerir isso
        </Button>
      </CardContent>
    </Card>
  );
}
