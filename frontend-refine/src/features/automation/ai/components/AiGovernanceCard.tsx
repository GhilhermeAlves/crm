"use client";

import { useEffect, useState } from "react";
import { Loader2, Save, ShieldCheck } from "lucide-react";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Label } from "@/components/ui/label";
import { Switch } from "@/components/ui/switch";
import { Textarea } from "@/components/ui/textarea";
import { Skeleton } from "@/components/ui/skeleton";
import { useAiGovernance, useUpdateAiGovernance } from "../hooks/useAi";

/**
 * Governança do copiloto: liga/desliga a avaliação no fechamento e adiciona
 * instruções extras ao prompt do copiloto do pipeline. Só para ai:agent-config.
 */
export function AiGovernanceCard() {
  const { data, isLoading } = useAiGovernance(true);
  const update = useUpdateAiGovernance();
  const [ratingEnabled, setRatingEnabled] = useState(true);
  const [instructions, setInstructions] = useState("");

  useEffect(() => {
    if (!data) return;
    setRatingEnabled(data.ratingEnabled);
    setInstructions(data.copilotExtraInstructions ?? "");
  }, [data]);

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <ShieldCheck className="h-4 w-4 text-primary" />
          Governança do copiloto
        </CardTitle>
        <CardDescription>
          Como o Léo sugere no pipeline e como o time avalia as sugestões no fechamento.
        </CardDescription>
      </CardHeader>
      <CardContent>
        {isLoading ? (
          <div className="space-y-3">
            <Skeleton className="h-10 w-full" />
            <Skeleton className="h-24 w-full" />
          </div>
        ) : (
          <form
            className="space-y-4"
            onSubmit={(event) => {
              event.preventDefault();
              update.mutate({
                ratingEnabled,
                copilotExtraInstructions: instructions.trim() || null,
              });
            }}
          >
            <div className="flex items-center justify-between gap-4 rounded-lg border p-3">
              <div>
                <Label htmlFor="ai-rating-enabled" className="text-sm">
                  Nota ao encerrar (4 critérios)
                </Label>
                <p className="text-xs text-muted-foreground">
                  Ao encerrar uma conversa, a IA dá uma nota de 1 a 5 em clareza, assertividade,
                  objetividade e utilidade do atendimento.
                </p>
              </div>
              <Switch
                id="ai-rating-enabled"
                checked={ratingEnabled}
                onCheckedChange={setRatingEnabled}
              />
            </div>

            <div className="space-y-1">
              <Label htmlFor="ai-copilot-instructions">Orientações extras na conversa</Label>
              <Textarea
                id="ai-copilot-instructions"
                value={instructions}
                onChange={(event) => setInstructions(event.target.value)}
                rows={5}
                maxLength={2000}
                placeholder="Ex.: priorize retomada de conversas paradas há mais de 2 dias; nunca prometa desconto sem aprovação."
              />
              <p className="text-xs text-muted-foreground">
                Entram nas sugestões de resposta da conversa e no copiloto do pipeline, além das
                regras padrão. Máximo de 2.000 caracteres.
              </p>
            </div>

            <div className="flex justify-end">
              <Button type="submit" disabled={update.isPending}>
                {update.isPending ? (
                  <Loader2 className="mr-2 h-4 w-4 animate-spin" />
                ) : (
                  <Save className="mr-2 h-4 w-4" />
                )}
                Salvar governança
              </Button>
            </div>
          </form>
        )}
      </CardContent>
    </Card>
  );
}
