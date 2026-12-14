"use client";

import { useRef, useState } from "react";
import { useRouter } from "next/navigation";
import { Filter, Plus, Search, Upload } from "lucide-react";
import { toast } from "sonner";
import { PageTitle } from "@/components/common/PageTitle";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { ROUTES } from "@/lib/constants";
import { AiKeyMissingBanner } from "@/features/automation/ai/components/AiCredentialsCard";
import { useAgentsOverview, useImportAgent } from "../hooks/useAgents";
import { STATUS_LABELS, type AgentStatus, type SenderAgentFile } from "../types/agents.types";
import { AgentFormDialog } from "./AgentFormDialog";
import { KnowledgeTab } from "./KnowledgeTab";
import { agentDetailHref, MyAgentsTab } from "./MyAgentsTab";
import { TemplatesTab } from "./TemplatesTab";

type Tab = "agentes" | "prontas" | "conhecimento";
type StatusFilter = AgentStatus | "TODOS";

/** Lê o arquivo sender.agent v1; devolve nulo quando não é um agente exportado. */
export function parseAgentFile(text: string): SenderAgentFile | null {
  try {
    const parsed = JSON.parse(text) as Partial<SenderAgentFile>;
    if (parsed.format !== "sender.agent" || parsed.version !== 1 || !parsed.agent?.name)
      return null;
    return parsed as SenderAgentFile;
  } catch {
    return null;
  }
}

/** Agentes de IA: KPIs, tabela de agentes, IAs prontas e base de conhecimento. */
export function AgentsPage({
  initialTab = "agentes",
  initialIntegration,
}: {
  initialTab?: Tab;
  initialIntegration?: string;
}) {
  const router = useRouter();
  const { data, isLoading } = useAgentsOverview();
  const importAgent = useImportAgent();
  const [tab, setTab] = useState<Tab>(initialTab);
  const [creating, setCreating] = useState(false);
  const [search, setSearch] = useState("");
  const [statusFilter, setStatusFilter] = useState<StatusFilter>("TODOS");
  const fileRef = useRef<HTMLInputElement>(null);

  const onImport = async (file: File) => {
    const parsed = parseAgentFile(await file.text());
    if (!parsed) {
      toast.error('Arquivo inválido: envie um JSON "sender.agent" versão 1.');
      return;
    }
    importAgent.mutate(parsed, { onSuccess: (agent) => router.push(agentDetailHref(agent.id)) });
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <PageTitle>Agentes de IA</PageTitle>
          {data ? (
            <p className="text-sm text-muted-foreground">
              {data.totalAgents} {data.totalAgents === 1 ? "Agente de IA" : "Agentes de IA"} ·{" "}
              {data.activeAgents} {data.activeAgents === 1 ? "ativo" : "ativos"} ·{" "}
              {data.conversationsLast30Days.toLocaleString("pt-BR")} conversas nos últimos 30 dias
            </p>
          ) : (
            <Skeleton className="mt-1 h-4 w-72" />
          )}
        </div>
        <div className="flex flex-wrap gap-2">
          <div className="relative">
            <Search className="pointer-events-none absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
            <Input
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setTab("agentes");
              }}
              placeholder="Buscar Agente de IA"
              aria-label="Buscar Agente de IA"
              className="w-56 pl-8"
            />
          </div>
          <DropdownMenu>
            <DropdownMenuTrigger asChild>
              <Button variant="outline">
                <Filter className="mr-2 h-4 w-4" />
                Filtrar
                {statusFilter !== "TODOS" && `: ${STATUS_LABELS[statusFilter]}`}
              </Button>
            </DropdownMenuTrigger>
            <DropdownMenuContent align="end">
              {(["TODOS", ...Object.keys(STATUS_LABELS)] as StatusFilter[]).map((s) => (
                <DropdownMenuItem
                  key={s}
                  onSelect={() => {
                    setStatusFilter(s);
                    setTab("agentes");
                  }}
                >
                  {s === "TODOS" ? "Todos os status" : STATUS_LABELS[s]}
                  {statusFilter === s && " ✓"}
                </DropdownMenuItem>
              ))}
            </DropdownMenuContent>
          </DropdownMenu>
          <input
            ref={fileRef}
            type="file"
            accept="application/json,.json"
            className="hidden"
            aria-label="Arquivo do agente"
            onChange={(e) => {
              const file = e.target.files?.[0];
              e.target.value = "";
              if (file) void onImport(file);
            }}
          />
          <Button
            variant="outline"
            disabled={importAgent.isPending}
            onClick={() => fileRef.current?.click()}
          >
            <Upload className="mr-2 h-4 w-4" />
            Importar
          </Button>
          <Button onClick={() => setCreating(true)}>
            <Plus className="mr-2 h-4 w-4" />
            Novo agente
          </Button>
        </div>
      </div>

      <AiKeyMissingBanner href={ROUTES.SETTINGS_AGENT_CONFIG} />

      <Tabs value={tab} onValueChange={(v) => setTab(v as Tab)}>
        <TabsList>
          <TabsTrigger value="agentes">Meus agentes de IA</TabsTrigger>
          <TabsTrigger value="prontas">IAs prontas</TabsTrigger>
          <TabsTrigger value="conhecimento">Base de conhecimento</TabsTrigger>
        </TabsList>
        <TabsContent value="agentes" className="pt-2">
          {isLoading ? (
            <Skeleton className="h-40 w-full" />
          ) : (
            <MyAgentsTab
              agents={data?.agents ?? []}
              channels={data?.channels ?? []}
              search={search}
              statusFilter={statusFilter}
            />
          )}
        </TabsContent>
        <TabsContent value="prontas" className="pt-2">
          <TemplatesTab onUsed={() => setTab("agentes")} initialIntegration={initialIntegration} />
        </TabsContent>
        <TabsContent value="conhecimento" className="pt-2">
          <KnowledgeTab agents={data?.agents ?? []} />
        </TabsContent>
      </Tabs>

      <AgentFormDialog
        open={creating}
        onOpenChange={setCreating}
        agents={data?.agents ?? []}
        onCreated={(agent) => router.push(agentDetailHref(agent.id))}
      />
    </div>
  );
}
