"use client";

import { useEffect, useState } from "react";
import { Loader2, Pencil, Wallet } from "lucide-react";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Switch } from "@/components/ui/switch";
import { Badge } from "@/components/ui/badge";
import { Skeleton } from "@/components/ui/skeleton";
import { cn } from "@/lib/utils";
import { useAiWallet, useUpdateAiWallet } from "../hooks/useAi";
import { AiPipelineLimitNotice } from "./AiPipelineLimitNotice";

const brl = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });

function money(value: number | null | undefined): string {
  return value == null ? "—" : brl.format(value);
}

function toNumber(value: string): number | null {
  const trimmed = value.trim();
  if (!trimmed) return null;
  const normalized = Number(trimmed.replace(/\./g, "").replace(",", "."));
  return Number.isFinite(normalized) ? normalized : null;
}

type Props = {
  /** Exibe os campos de recarga/teto para quem tem ai:agent-config. */
  canManage?: boolean;
  className?: string;
};

/**
 * Carteira única de IA: saldo, teto mensal, consumo de hoje e verba do
 * pipeline do Léo. Valores vindos de GET /api/v1/ai/wallet (backend calcula o
 * gasto a partir do ledger, nunca confia no cliente).
 */
export function AiWalletCard({ canManage = false, className }: Props) {
  const { data, isLoading } = useAiWallet(true);
  const update = useUpdateAiWallet();
  const [editing, setEditing] = useState(false);
  const [balance, setBalance] = useState("");
  const [allowance, setAllowance] = useState("");
  const [pipeline, setPipeline] = useState("");
  const [hardBlock, setHardBlock] = useState(false);

  useEffect(() => {
    if (!data) return;
    setBalance(data.availableBalanceBrl?.toString() ?? "");
    setAllowance(data.monthlyAllowanceBrl?.toString() ?? "");
    setPipeline(data.pipelineLimitBrl?.toString() ?? "");
    setHardBlock(data.hardBlockEnabled);
  }, [data]);

  if (isLoading) {
    return (
      <Card className={className}>
        <CardHeader>
          <Skeleton className="h-5 w-40" />
          <Skeleton className="h-3 w-56" />
        </CardHeader>
        <CardContent className="space-y-3">
          <Skeleton className="h-10 w-full" />
          <Skeleton className="h-10 w-full" />
        </CardContent>
      </Card>
    );
  }

  const monthlyPct =
    data && data.monthlyAllowanceBrl && data.monthlyAllowanceBrl > 0
      ? Math.min(100, Math.round((data.monthlySpentBrl / data.monthlyAllowanceBrl) * 100))
      : null;

  return (
    <Card className={className}>
      <CardHeader className="flex-row items-start justify-between space-y-0">
        <div>
          <CardTitle className="flex items-center gap-2">
            <Wallet className="h-4 w-4 text-primary" />
            Carteira de IA
          </CardTitle>
          <CardDescription>
            Saldo único que abastece Léo, copiloto, automações e mídia.
          </CardDescription>
        </div>
        {canManage && (
          <Button
            variant="ghost"
            size="sm"
            onClick={() => setEditing((value) => !value)}
            aria-label={editing ? "Fechar edição" : "Editar carteira"}
          >
            <Pencil className="h-4 w-4" />
          </Button>
        )}
      </CardHeader>
      <CardContent className="space-y-4">
        <div className="grid gap-3 sm:grid-cols-2">
          <div className="rounded-lg border bg-muted/30 p-3">
            <p className="text-xs text-muted-foreground">Saldo disponível</p>
            <p
              className={cn(
                "text-lg font-semibold",
                (data?.availableBalanceBrl ?? 0) <= 0 && "text-destructive",
              )}
            >
              {money(data?.availableBalanceBrl)}
            </p>
          </div>
          <div className="rounded-lg border bg-muted/30 p-3">
            <p className="text-xs text-muted-foreground">Gasto no mês</p>
            <p className="text-lg font-semibold">
              {money(data?.monthlySpentBrl)}
              {data?.monthlyAllowanceBrl != null && (
                <span className="ml-1 text-xs font-normal text-muted-foreground">
                  / {money(data.monthlyAllowanceBrl)}
                </span>
              )}
            </p>
            {monthlyPct != null && (
              <div className="mt-1 h-1.5 overflow-hidden rounded-full bg-muted">
                <div
                  className={cn(
                    "h-full rounded-full",
                    monthlyPct >= 100 ? "bg-destructive" : "bg-primary",
                  )}
                  style={{ width: `${monthlyPct}%` }}
                />
              </div>
            )}
          </div>
          <div className="rounded-lg border bg-muted/30 p-3">
            <p className="text-xs text-muted-foreground">Hoje (empresa)</p>
            <p className="text-sm font-medium">{money(data?.todayCompanySpentBrl)}</p>
          </div>
          <div className="rounded-lg border bg-muted/30 p-3">
            <p className="text-xs text-muted-foreground">Hoje (você)</p>
            <p className="text-sm font-medium">{money(data?.todayUserSpentBrl)}</p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2 text-xs">
          <span className="text-muted-foreground">Pipeline do Léo:</span>
          <span className="font-medium">
            {money(data?.pipelineSpentBrl)} / {money(data?.pipelineLimitBrl)}
          </span>
          {data?.pipelineBlocked ? (
            <Badge variant="destructive">Bloqueado</Badge>
          ) : (
            <Badge variant="secondary">Liberado</Badge>
          )}
          {data?.hardBlockEnabled && <Badge variant="outline">Bloqueio total ativo</Badge>}
        </div>

        <AiPipelineLimitNotice />

        {canManage && editing && (
          <form
            className="space-y-3 rounded-lg border p-3"
            onSubmit={(event) => {
              event.preventDefault();
              update.mutate(
                {
                  availableBalanceBrl: toNumber(balance),
                  monthlyAllowanceBrl: toNumber(allowance),
                  pipelineLimitBrl: toNumber(pipeline),
                  hardBlockEnabled: hardBlock,
                },
                { onSuccess: () => setEditing(false) },
              );
            }}
          >
            <div className="grid gap-3 sm:grid-cols-3">
              <div className="space-y-1">
                <Label htmlFor="ai-wallet-balance">Saldo (R$)</Label>
                <Input
                  id="ai-wallet-balance"
                  inputMode="decimal"
                  value={balance}
                  onChange={(event) => setBalance(event.target.value)}
                  placeholder="0,00"
                />
              </div>
              <div className="space-y-1">
                <Label htmlFor="ai-wallet-allowance">Teto mensal (R$)</Label>
                <Input
                  id="ai-wallet-allowance"
                  inputMode="decimal"
                  value={allowance}
                  onChange={(event) => setAllowance(event.target.value)}
                  placeholder="0,00"
                />
              </div>
              <div className="space-y-1">
                <Label htmlFor="ai-wallet-pipeline">Teto da IA do pipeline (R$)</Label>
                <Input
                  id="ai-wallet-pipeline"
                  inputMode="decimal"
                  value={pipeline}
                  onChange={(event) => setPipeline(event.target.value)}
                  placeholder="0,00"
                />
              </div>
            </div>
            <div className="flex items-center gap-2">
              <Switch
                id="ai-wallet-hard-block"
                checked={hardBlock}
                onCheckedChange={setHardBlock}
              />
              <Label htmlFor="ai-wallet-hard-block" className="font-normal">
                Bloquear chamadas de IA quando o saldo/teto acabar
              </Label>
            </div>
            <div className="flex justify-end gap-2">
              <Button type="button" variant="ghost" size="sm" onClick={() => setEditing(false)}>
                Cancelar
              </Button>
              <Button type="submit" size="sm" disabled={update.isPending}>
                {update.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
                Salvar
              </Button>
            </div>
          </form>
        )}
      </CardContent>
    </Card>
  );
}
