"use client";

import Link from "next/link";
import { formatDistanceToNow } from "date-fns";
import { ptBR } from "date-fns/locale";
import { AlertTriangle, ArrowRight, BellOff, Clock, MessageSquare, Sparkles } from "lucide-react";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Skeleton } from "@/components/ui/skeleton";
import { cn } from "@/lib/utils";
import { useAiInsights, useMuteInsight, useSnoozeInsight } from "../hooks/useAi";
import type { AiInsight, AiInsightSeverity } from "../types/ai.types";

const SEVERITY: Record<AiInsightSeverity, { label: string; card: string; badge: string }> = {
  CRITICAL: {
    label: "Crítico",
    card: "border-destructive/40 bg-destructive/5",
    badge: "bg-destructive text-destructive-foreground",
  },
  WARNING: {
    label: "Atenção",
    card: "border-amber-400/50 bg-amber-50/60 dark:bg-amber-950/20",
    badge: "bg-amber-500 text-white",
  },
  INFO: {
    label: "Informativo",
    card: "border-border",
    badge: "bg-secondary text-secondary-foreground",
  },
};

function statusLabel(insight: AiInsight): string | null {
  if (insight.status === "SNOOZED") return "Adiado";
  if (insight.status === "MUTED" || insight.muted) return "Silenciado";
  if (insight.status === "RESOLVED") return "Resolvido";
  return null;
}

type Props = {
  /** Filtra por tipo (ex.: ["QUEUE_WAITING"]). Vazio mostra todos. */
  types?: string[];
  emptyMessage?: string;
  title?: string;
  description?: string;
  className?: string;
  /** "Perguntar ao assistente": recebe a pergunta pronta para o chat. */
  onAsk?: (question: string) => void;
};

/**
 * Sinais proativos do Léo (fila esperando, SLA estourando). O backend só
 * emite quando há dado real do período; aqui só apresentamos e permitimos
 * adiar/silenciar e abrir a rota de ação.
 */
export function AiInsightList({
  types,
  emptyMessage = "Tudo em dia por aqui. Nenhum sinal crítico no momento.",
  title = "Sinais de hoje",
  description = "O Léo acompanha a fila e o tempo de primeira resposta em tempo real.",
  className,
  onAsk,
}: Props) {
  const { data, isLoading } = useAiInsights(true);
  const snooze = useSnoozeInsight();
  const mute = useMuteInsight();

  const insights = (data ?? []).filter(
    (insight) => !types || types.length === 0 || types.includes(insight.type),
  );

  return (
    <Card className={className}>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <Sparkles className="h-4 w-4 text-primary" />
          {title}
        </CardTitle>
        <CardDescription>{description}</CardDescription>
      </CardHeader>
      <CardContent className="space-y-3">
        {isLoading && (
          <>
            <Skeleton className="h-20 w-full" />
            <Skeleton className="h-20 w-full" />
          </>
        )}

        {!isLoading && insights.length === 0 && (
          <p className="py-6 text-center text-sm text-muted-foreground">{emptyMessage}</p>
        )}

        {!isLoading &&
          insights.map((insight) => {
            const tone = SEVERITY[insight.severity] ?? SEVERITY.INFO;
            const status = statusLabel(insight);
            const busy = snooze.isPending || mute.isPending;
            return (
              <div key={insight.id} className={cn("rounded-lg border p-3", tone.card)}>
                <div className="flex items-start justify-between gap-2">
                  <div className="min-w-0">
                    <p className="flex items-center gap-1.5 text-sm font-semibold">
                      {insight.severity === "CRITICAL" && (
                        <AlertTriangle className="h-4 w-4 shrink-0 text-destructive" />
                      )}
                      {insight.title}
                    </p>
                    {insight.description && (
                      <p className="mt-1 text-sm text-muted-foreground">{insight.description}</p>
                    )}
                    <p className="mt-1 flex items-center gap-1 text-xs text-muted-foreground">
                      <Clock className="h-3 w-3" />
                      {formatDistanceToNow(new Date(insight.updatedAt), {
                        addSuffix: true,
                        locale: ptBR,
                      })}
                    </p>
                  </div>
                  <Badge className={cn("shrink-0", tone.badge)}>{tone.label}</Badge>
                </div>

                <div className="mt-3 flex flex-wrap items-center gap-2">
                  {status && <Badge variant="outline">{status}</Badge>}
                  {insight.actionRoute && (
                    <Button asChild variant="secondary" size="sm">
                      <Link href={insight.actionRoute}>
                        Abrir a conversa
                        <ArrowRight className="ml-1 h-3.5 w-3.5" />
                      </Link>
                    </Button>
                  )}
                  {onAsk && (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() =>
                        onAsk(
                          `Sobre o alerta "${insight.title}"${
                            insight.description ? ` (${insight.description})` : ""
                          }: o que devo fazer agora?`,
                        )
                      }
                    >
                      <MessageSquare className="mr-1 h-3.5 w-3.5" />
                      Perguntar ao assistente
                    </Button>
                  )}
                  {insight.status === "OPEN" && (
                    <>
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={busy}
                        onClick={() => snooze.mutate({ id: insight.id, hours: 4 })}
                      >
                        Agora não
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        disabled={busy}
                        onClick={() => mute.mutate(insight.id)}
                      >
                        <BellOff className="mr-1 h-3.5 w-3.5" />
                        Não sugerir isso
                      </Button>
                    </>
                  )}
                </div>
              </div>
            );
          })}
      </CardContent>
    </Card>
  );
}
