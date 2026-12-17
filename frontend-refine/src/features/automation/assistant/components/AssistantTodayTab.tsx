"use client";

import { useState } from "react";
import Link from "next/link";
import { CheckCircle2, Circle } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { useAssistantToday, useDismissItem } from "../hooks/useAssistant";
import { longDate } from "../lib/format";
import type { AssistantSetupStep } from "../types/assistant.types";
import { QueryState } from "./QueryState";
import { SignalCard } from "./SignalCard";

/** Aba Hoje: primeiros passos, o que precisa de atenção e o que mudou na semana. */
export function AssistantTodayTab() {
  const query = useAssistantToday();
  const dismiss = useDismissItem();
  const today = query.data;

  return (
    <div className="w-full min-w-0 flex-1 space-y-4">
      <div className="w-full">
        <h2 className="text-xl font-semibold">Hoje</h2>
        {today && <p className="text-sm text-muted-foreground">{longDate(today.date)}</p>}
      </div>
      <QueryState query={query} />
      {today && (
        <>
          <Onboarding steps={today.steps} />
          {today.cards.length > 0 ? (
            <div className="grid w-full grid-cols-1 gap-4 xl:grid-cols-2">
              {today.cards.map((card) => (
                <SignalCard key={card.key} card={card} />
              ))}
            </div>
          ) : (
            <p className="w-full rounded-lg border p-6 text-center text-sm text-muted-foreground">
              Nada pedindo a sua atenção agora.
            </p>
          )}
          <Card className="w-full">
            <CardHeader>
              <CardTitle className="text-base">O que mudou nos últimos 7 dias</CardTitle>
            </CardHeader>
            <CardContent>
              {today.changes.length === 0 ? (
                <p className="text-sm text-muted-foreground">
                  Nenhuma mudança para mostrar em relação aos 7 dias anteriores.
                </p>
              ) : (
                <ul className="w-full divide-y">
                  {today.changes.map((change) => (
                    <li key={change.key} className="flex w-full items-center gap-3 py-2 text-sm">
                      <span className="min-w-0 flex-1">{change.text}</span>
                      <Badge variant={change.improved ? "secondary" : "destructive"}>
                        {change.improved ? "melhorou" : "piorou"}
                      </Badge>
                      <Button
                        size="sm"
                        variant="ghost"
                        disabled={dismiss.isPending}
                        onClick={() => dismiss.mutate({ key: change.key, kind: "DISMISS" })}
                      >
                        Dispensar
                      </Button>
                    </li>
                  ))}
                </ul>
              )}
            </CardContent>
          </Card>
        </>
      )}
    </div>
  );
}

function Onboarding({ steps }: { steps: AssistantSetupStep[] }) {
  const [all, setAll] = useState(false);
  const done = steps.filter((step) => step.done).length;
  const next = steps.find((step) => !step.done);
  if (!next) return null;
  return (
    <Card className="w-full">
      <CardContent className="w-full space-y-3 p-4">
        <div className="flex w-full flex-wrap items-center justify-between gap-2">
          <p className="text-sm">
            <span className="text-muted-foreground">Próximo passo: </span>
            <span className="font-semibold">{next.label}</span>
            <span className="text-muted-foreground">
              {" "}
              — {done} de {steps.length}
            </span>
          </p>
          <div className="flex gap-2">
            <Button asChild size="sm">
              <Link href={next.route}>Me mostre</Link>
            </Button>
            <Button size="sm" variant="outline" aria-expanded={all} onClick={() => setAll(!all)}>
              {all ? "Esconder passos" : "Ver todos os passos"}
            </Button>
          </div>
        </div>
        <div className="h-1.5 w-full overflow-hidden rounded-full bg-muted">
          <div className="h-full bg-primary" style={{ width: `${(done / steps.length) * 100}%` }} />
        </div>
        {all && (
          <ul className="w-full space-y-2">
            {steps.map((step) => (
              <li key={step.key} className="flex items-center gap-2 text-sm">
                {step.done ? (
                  <CheckCircle2 className="h-4 w-4 text-emerald-600" aria-label="Concluído" />
                ) : (
                  <Circle className="h-4 w-4 text-muted-foreground" aria-label="Pendente" />
                )}
                {step.done ? (
                  <span className="text-muted-foreground">{step.label}</span>
                ) : (
                  <Link href={step.route} className="hover:underline">
                    {step.label}
                  </Link>
                )}
              </li>
            ))}
          </ul>
        )}
      </CardContent>
    </Card>
  );
}
