"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { ArrowLeft, Check, EyeOff, FlaskConical, Gauge, Loader2, Power } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { ROUTES } from "@/lib/constants";
import {
  useAgent,
  useAgentReadiness,
  useAgentsOverview,
  useUpdateAgent,
} from "../../hooks/useAgents";
import type { AgentSettings } from "../../types/agents.types";
import { ActivationDialog } from "../ActivationDialog";
import { AgentAvatar } from "../AgentAvatar";
import { ChannelLinkDialog } from "../ChannelLinkDialog";
import { DeactivationDialog } from "../DeactivationDialog";
import { AgentStatusBadge, statusOf } from "../StatusBadge";
import { AgentKnowledgeTab } from "./AgentKnowledgeTab";
import { AppsTab } from "./AppsTab";
import { CallsTab } from "./CallsTab";
import { sameDraft, toDraft, type AgentDraft } from "./draft";
import { HistoryTab } from "./HistoryTab";
import { IntentsTab } from "./IntentsTab";
import { PersonaTab } from "./PersonaTab";
import { SandboxDialog } from "./SandboxDialog";
import { TestSuiteTab } from "./TestSuiteTab";

export type DetailTab =
  "persona" | "intencoes" | "conhecimento" | "ligacoes" | "apps" | "historico" | "teste";

/** Para onde levar o usuário ao resolver um item da prontidão. */
export const RESOLVE_TAB: Record<string, DetailTab> = {
  NO_CHANNEL: "persona",
  EMPTY_INSTRUCTIONS: "persona",
  NO_GREETING: "persona",
  NO_INTENTS: "intencoes",
  NO_KNOWLEDGE: "conhecimento",
};

/** Tela interna do agente: cabeçalho, prontidão, modo sombra e as 7 abas. */
export function AgentDetailPage({ id }: { id: string }) {
  const router = useRouter();
  const { data: agent, isLoading } = useAgent(id);
  const overview = useAgentsOverview();
  const readiness = useAgentReadiness(id);
  const update = useUpdateAgent();

  const [draft, setDraft] = useState<AgentDraft | null>(null);
  const [tab, setTab] = useState<DetailTab>("persona");
  const [testing, setTesting] = useState(false);
  const [activating, setActivating] = useState(false);
  const [linking, setLinking] = useState(false);
  const [deactivating, setDeactivating] = useState(false);
  /** Modal que abriu o de vincular: ao fechar, volta para ele. */
  const [returnTo, setReturnTo] = useState<"activate" | "deactivate" | null>(null);

  useEffect(() => {
    if (agent) setDraft(toDraft(agent));
  }, [agent]);

  if (isLoading || !agent || !draft) {
    return <Skeleton className="h-96 w-full" />;
  }

  const saved = sameDraft(draft, toDraft(agent));
  const status = statusOf(agent);
  const percent = readiness.data?.readinessPercent ?? 0;
  const onChange = (patch: Partial<AgentDraft>) => setDraft({ ...draft, ...patch });
  const onSettings = (patch: Partial<AgentSettings>) =>
    setDraft({ ...draft, settings: { ...draft.settings, ...patch } });
  const save = (next: AgentDraft = draft) => update.mutate({ id, request: next });
  const props = { agent, draft, onChange, onSettings };

  const resolve = (code: string) => {
    setActivating(false);
    if (code === "NOT_TESTED") setTesting(true);
    else if (code === "NO_MAIL") router.push(ROUTES.SETTINGS_EMAIL);
    else if (code === "NO_CHANNEL") {
      setReturnTo("activate");
      setLinking(true);
    } else if (RESOLVE_TAB[code]) setTab(RESOLVE_TAB[code]);
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-start gap-3">
        <Button
          variant="ghost"
          size="icon"
          aria-label="Voltar"
          onClick={() => router.push(ROUTES.SETTINGS_AGENTS)}
        >
          <ArrowLeft className="h-4 w-4" />
        </Button>
        <AgentAvatar category={agent.avatarCategory} avatarId={agent.avatarId} />
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-xl font-semibold">{agent.name}</h1>
            <AgentStatusBadge status={status} />
            {saved ? (
              <Badge variant="outline" className="gap-1 text-emerald-700">
                <Check className="h-3 w-3" />
                Salvo
              </Badge>
            ) : (
              <Badge variant="outline" className="text-amber-700">
                Alterações não salvas
              </Badge>
            )}
          </div>
          {agent.description && (
            <p className="text-sm text-muted-foreground">{agent.description}</p>
          )}
          <p className="text-xs text-muted-foreground">
            {agent.conversations30d} atendimentos nos últimos 30 dias
          </p>
        </div>
        <div className="flex gap-2">
          <Button variant="outline" onClick={() => setTesting(true)}>
            <FlaskConical className="mr-2 h-4 w-4" />
            Testar
          </Button>
          {status !== "LIGADO" ? (
            <Button variant="outline" onClick={() => setActivating(true)}>
              <Power className="mr-2 h-4 w-4" />
              Ligar
            </Button>
          ) : (
            <Button variant="outline" onClick={() => setDeactivating(true)}>
              <Power className="mr-2 h-4 w-4" />
              Desligar
            </Button>
          )}
          <Button disabled={saved || update.isPending} onClick={() => save()}>
            {update.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
            Salvar alterações
          </Button>
        </div>
      </div>

      {percent < 100 && (
        <div className="flex items-center gap-3 rounded-lg border border-amber-200 bg-amber-50 p-3 text-sm dark:bg-amber-950/30">
          <Gauge className="h-4 w-4 text-amber-700" />
          <span className="flex-1">
            <strong>{percent}% pronta</strong> — ainda falta configurar alguns pontos.
          </span>
          <Button size="sm" variant="outline" onClick={() => setActivating(true)}>
            Ver o que fazer
          </Button>
        </div>
      )}

      {!agent.settings?.shadowModeEnabled ? (
        <div className="flex items-center gap-3 rounded-lg border p-3 text-sm">
          <EyeOff className="h-4 w-4 text-muted-foreground" />
          <span className="flex-1">
            Modo sombra: o agente escreve a resposta sem enviar, para você comparar com a da equipe.
          </span>
          <Button
            size="sm"
            variant="outline"
            disabled={update.isPending}
            onClick={() =>
              save({ ...draft, settings: { ...draft.settings, shadowModeEnabled: true } })
            }
          >
            Começar o modo sombra
          </Button>
        </div>
      ) : (
        <div className="flex items-center gap-3 rounded-lg border border-primary/40 p-3 text-sm">
          <EyeOff className="h-4 w-4 text-primary" />
          <span className="flex-1">Modo sombra ativo: nada é enviado aos clientes.</span>
          <Button
            size="sm"
            variant="ghost"
            disabled={update.isPending}
            onClick={() =>
              save({ ...draft, settings: { ...draft.settings, shadowModeEnabled: false } })
            }
          >
            Encerrar
          </Button>
        </div>
      )}

      <Tabs value={tab} onValueChange={(v) => setTab(v as DetailTab)}>
        <TabsList className="flex-wrap">
          <TabsTrigger value="persona">Persona</TabsTrigger>
          <TabsTrigger value="intencoes">Intenções</TabsTrigger>
          <TabsTrigger value="conhecimento">Base de conhecimento</TabsTrigger>
          <TabsTrigger value="ligacoes">Ligações</TabsTrigger>
          <TabsTrigger value="apps">Apps conectados</TabsTrigger>
          <TabsTrigger value="historico">Histórico</TabsTrigger>
          <TabsTrigger value="teste">Conjunto de teste</TabsTrigger>
        </TabsList>
        <TabsContent value="persona" className="pt-2">
          <PersonaTab {...props} onLinkChannel={() => setLinking(true)} />
        </TabsContent>
        <TabsContent value="intencoes" className="pt-2">
          <IntentsTab {...props} />
        </TabsContent>
        <TabsContent value="conhecimento" className="pt-2">
          <AgentKnowledgeTab agent={agent} />
        </TabsContent>
        <TabsContent value="ligacoes" className="pt-2">
          <CallsTab {...props} />
        </TabsContent>
        <TabsContent value="apps" className="pt-2">
          <AppsTab {...props} />
        </TabsContent>
        <TabsContent value="historico" className="pt-2">
          <HistoryTab agent={agent} dirty={!saved} />
        </TabsContent>
        <TabsContent value="teste" className="pt-2">
          <TestSuiteTab agent={agent} />
        </TabsContent>
      </Tabs>

      <SandboxDialog agent={agent} open={testing} onOpenChange={setTesting} />
      <ActivationDialog
        agent={activating ? agent : null}
        onOpenChange={(v) => !v && setActivating(false)}
        onResolve={resolve}
      />
      <DeactivationDialog
        agent={deactivating ? agent : null}
        channels={overview.data?.channels ?? []}
        onOpenChange={(v) => !v && setDeactivating(false)}
        onUnlink={() => {
          setDeactivating(false);
          setReturnTo("deactivate");
          setLinking(true);
        }}
      />
      <ChannelLinkDialog
        open={linking}
        onOpenChange={(v) => {
          setLinking(v);
          if (v) return;
          if (returnTo === "activate") setActivating(true);
          if (returnTo === "deactivate") setDeactivating(true);
          setReturnTo(null);
        }}
        agent={agent}
        agents={overview.data?.agents ?? []}
        channels={overview.data?.channels ?? []}
      />
    </div>
  );
}
