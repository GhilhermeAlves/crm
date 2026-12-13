"use client";

import { useState } from "react";
import Link from "next/link";
import {
  CheckCircle2,
  FileText,
  MessageSquare,
  Smartphone,
  Sparkles,
  TrendingUp,
  Wallet,
} from "lucide-react";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { useWhatsAppConnected } from "@/features/clinical/anamnesis/hooks/usePatientFormRequests";
import { useAiInsights, useAiPermissions, useAiWallet } from "../hooks/useAi";
import { AiChatAssistant } from "./AiChatAssistant";
import { AiDailyReportPanel } from "./AiDailyReportPanel";
import { AiGovernanceCard } from "./AiGovernanceCard";
import { AiInsightList } from "./AiInsightList";
import { AiWalletCard } from "./AiWalletCard";

export type AssistantTab = "conversa" | "hoje" | "crescer" | "relatorio";

const VALID_TABS: AssistantTab[] = ["conversa", "hoje", "crescer", "relatorio"];

export function resolveAssistantTab(value: string | null | undefined): AssistantTab {
  return VALID_TABS.includes(value as AssistantTab) ? (value as AssistantTab) : "conversa";
}

const brl = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });

function money(value: number | null | undefined): string {
  return value == null ? "—" : brl.format(value);
}

/** Rodapé da sidebar: carteira unificada em formato compacto. */
function WalletFooter() {
  const { data } = useAiWallet(true);
  if (!data) return null;
  return (
    <div className="space-y-1 text-xs">
      <p className="flex items-center gap-1.5 font-semibold">
        <Wallet className="h-3.5 w-3.5 text-primary" />
        Carteira de IA
      </p>
      <p className="flex justify-between">
        <span className="text-muted-foreground">Disponível agora</span>
        <span className="font-medium">{money(data.availableBalanceBrl)}</span>
      </p>
      <p className="flex justify-between">
        <span className="text-muted-foreground">Franquia do mês · usado</span>
        <span className="font-medium">
          {money(data.monthlyAllowanceBrl)} · {money(data.monthlySpentBrl)}
        </span>
      </p>
    </div>
  );
}

/** Progresso de configuração inicial (ex.: conectar o WhatsApp). */
function OnboardingCard() {
  const whatsappConnected = useWhatsAppConnected();
  const steps = [
    { done: whatsappConnected, label: "Conectar o WhatsApp", href: "/settings/whatsapp" },
  ];
  const done = steps.filter((s) => s.done).length;
  if (done === steps.length) return null;
  return (
    <Card>
      <CardHeader>
        <CardTitle className="text-base">Primeiros passos</CardTitle>
        <CardDescription>
          {done} de {steps.length} concluídos. Com tudo conectado, o Léo acompanha a fila de
          verdade.
        </CardDescription>
      </CardHeader>
      <CardContent className="space-y-3">
        <div className="h-2 w-full overflow-hidden rounded-full bg-muted">
          <div
            className="h-full bg-primary transition-all"
            style={{ width: `${(done / steps.length) * 100}%` }}
          />
        </div>
        {steps.map((step) => (
          <div key={step.label} className="flex items-center justify-between gap-2 text-sm">
            <span className="flex items-center gap-2">
              {step.done ? (
                <CheckCircle2 className="h-4 w-4 text-emerald-600" />
              ) : (
                <Smartphone className="h-4 w-4 text-muted-foreground" />
              )}
              {step.label}
            </span>
            {!step.done && (
              <Button asChild size="sm" variant="outline">
                <Link href={step.href}>Conectar</Link>
              </Button>
            )}
          </div>
        ))}
      </CardContent>
    </Card>
  );
}

type Props = {
  initialTab?: AssistantTab;
};

/**
 * Espaço do Léo em quatro abas: conversa livre, sinais de hoje, onde crescer e
 * o relatório do dia. A carteira e a governança aparecem para quem gerencia.
 */
export function AiAssistantWorkspace({ initialTab = "conversa" }: Props) {
  const [tab, setTab] = useState<AssistantTab>(initialTab);
  const [draft, setDraft] = useState<{ text: string; nonce: number } | null>(null);
  const { canManageAgentConfig } = useAiPermissions();
  const { data: wallet } = useAiWallet(true);
  const { data: insights } = useAiInsights(true);
  const openCount = (insights ?? []).filter((i) => i.status === "OPEN").length;

  const askAssistant = (question: string) => {
    setDraft({ text: question, nonce: Date.now() });
    setTab("conversa");
  };

  return (
    <Tabs value={tab} onValueChange={(value) => setTab(resolveAssistantTab(value))}>
      <div className="mb-2 flex flex-wrap items-center justify-between gap-2">
        <TabsList className="h-auto flex-wrap justify-start gap-1 p-1">
          <TabsTrigger value="conversa" className="gap-1.5">
            <MessageSquare className="h-4 w-4" />
            Conversa
          </TabsTrigger>
          <TabsTrigger value="hoje" className="gap-1.5">
            <Sparkles className="h-4 w-4" />
            Hoje
            {openCount > 0 && (
              <Badge variant="destructive" className="h-5 min-w-5 px-1.5 text-[10px]">
                {openCount}
              </Badge>
            )}
          </TabsTrigger>
          <TabsTrigger value="crescer" className="gap-1.5">
            <TrendingUp className="h-4 w-4" />
            Para crescer
          </TabsTrigger>
          <TabsTrigger value="relatorio" className="gap-1.5">
            <FileText className="h-4 w-4" />
            Relatório
          </TabsTrigger>
        </TabsList>
        {wallet && (
          <p className="text-xs text-muted-foreground">
            Você hoje no assistente:{" "}
            <span className="font-semibold text-foreground">{money(wallet.todayUserSpentBrl)}</span>
          </p>
        )}
      </div>

      <TabsContent value="conversa">
        <AiChatAssistant draft={draft} sidebarFooter={<WalletFooter />} showDailyReportShortcut />
      </TabsContent>

      <TabsContent value="hoje">
        <div className="grid gap-4 lg:grid-cols-2">
          <div className="space-y-4">
            <OnboardingCard />
            <AiInsightList title="Sinais de hoje" onAsk={askAssistant} />
          </div>
          <AiWalletCard canManage={canManageAgentConfig} />
        </div>
      </TabsContent>

      <TabsContent value="crescer">
        <div className="grid gap-4 lg:grid-cols-2">
          <AiInsightList
            title="Onde crescer agora"
            description="O que está travando venda e resposta neste momento, com o atalho para agir."
            emptyMessage="Sem gargalos no momento. Bom momento para prospectar."
            onAsk={askAssistant}
          />
          <AiWalletCard canManage={canManageAgentConfig} />
        </div>
      </TabsContent>

      <TabsContent value="relatorio">
        <div className="space-y-4">
          <AiDailyReportPanel />
          {canManageAgentConfig && <AiGovernanceCard />}
        </div>
      </TabsContent>
    </Tabs>
  );
}
