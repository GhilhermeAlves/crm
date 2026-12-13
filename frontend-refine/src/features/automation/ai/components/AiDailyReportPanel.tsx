"use client";

import { useState } from "react";
import Link from "next/link";
import { format } from "date-fns";
import { ptBR } from "date-fns/locale";
import { FileText, Loader2, Sparkles } from "lucide-react";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { useGenerateDailyReport } from "../hooks/useAi";
import type { AiDailyReport } from "../types/ai.types";

/**
 * Relatório do dia do Léo. O backend monta o panorama real (pipeline, fila,
 * agenda) e grava a resposta numa conversa do assistente; aqui disparamos e
 * mostramos o texto devolvido.
 */
export function AiDailyReportPanel() {
  const generate = useGenerateDailyReport();
  const [report, setReport] = useState<AiDailyReport | null>(null);

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <FileText className="h-4 w-4 text-primary" />
          Relatório do dia
        </CardTitle>
        <CardDescription>
          Um panorama do seu dia: o que está esperando, o que está parado e onde agir primeiro.
        </CardDescription>
      </CardHeader>
      <CardContent className="space-y-4">
        <Button
          type="button"
          onClick={() => generate.mutate(undefined, { onSuccess: (data) => setReport(data) })}
          disabled={generate.isPending}
        >
          {generate.isPending ? (
            <Loader2 className="mr-2 h-4 w-4 animate-spin" />
          ) : (
            <Sparkles className="mr-2 h-4 w-4" />
          )}
          {report ? "Gerar novamente" : "Gerar relatório do dia"}
        </Button>

        {report && (
          <div className="rounded-lg border bg-muted/30 p-4">
            <p className="whitespace-pre-wrap text-sm leading-relaxed">{report.report}</p>
            <p className="mt-3 flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
              Gerado por {report.provider} em{" "}
              {format(new Date(report.generatedAt), "dd/MM/yyyy 'às' HH:mm", { locale: ptBR })}
              <Link
                href="/assistant"
                className="font-medium text-primary underline underline-offset-2"
              >
                Continuar no chat
              </Link>
            </p>
          </div>
        )}

        {!report && !generate.isPending && (
          <p className="text-sm text-muted-foreground">
            Nenhum relatório gerado nesta visita. O histórico fica salvo no chat do Léo.
          </p>
        )}
      </CardContent>
    </Card>
  );
}
