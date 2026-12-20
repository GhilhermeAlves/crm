"use client";

import { useEffect, useMemo, useState, type ReactNode } from "react";
import Link from "next/link";
import { Save, Loader2, AlertTriangle } from "lucide-react";
import { ROUTES } from "@/lib/constants";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAppointmentTypes } from "@/features/sales/scheduling/hooks/useScheduling";
import {
  useAgentConfig,
  useUpdateAgentConfig,
  useAiPermissions,
} from "@/features/automation/ai/hooks/useAi";
import type {
  AgentConfig,
  AgentConfigRequest,
  VoiceReplyMode,
} from "@/features/automation/ai/types/ai.types";
import { PageTitle } from "@/components/common/PageTitle";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Switch } from "@/components/ui/switch";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { MODELS } from "@/features/automation/agents/types/agents.types";
import { Skeleton } from "@/components/ui/skeleton";
import { AiGovernanceCard } from "@/features/automation/ai/components/AiGovernanceCard";
import { AiWalletCard } from "@/features/automation/ai/components/AiWalletCard";
import { AiCredentialsCard } from "@/features/automation/ai/components/AiCredentialsCard";

/** Select não aceita valor vazio: este marca "usar o padrão do provedor". */
const PROVIDER_DEFAULT = "__provider_default__";

/** Modelos OpenAI (a chave da empresa); um valor antigo fora da lista continua visível. */
function modelOptions(current: string): string[] {
  const list: string[] = [...MODELS];
  return current && !list.includes(current) ? [current, ...list] : list;
}

/**
 * Configuração do Agente de IA, organizada pela arquitetura do agente:
 * Identidade · Comportamento · Ferramentas · Modelo · Conversação.
 *
 * Só ficam aqui as configurações PERMANENTES. Dados da clínica, do paciente,
 * agenda, histórico e memórias são carregados pelo CRM no momento de cada
 * resposta — não precisam (nem devem) ser escritos no texto do agente.
 *
 * O "prompt legado" continua funcionando enquanto Identidade e Comportamento
 * estiverem vazios. A empresa nunca vem do formulário (RLS FORCE no backend).
 */

/** Estado do formulário: listas de regras/instruções editadas como "uma por linha". */
type Draft = {
  aiEnabled: boolean;
  allowAutoReply: boolean;
  systemPrompt: string;
  name: string;
  description: string;
  persona: string;
  objective: string;
  tone: string;
  rules: string;
  instructions: string;
  model: string;
  temperature: string;
  maxTokens: string;
  cooldownMinutes: number;
  maxChars: number;
  voiceReplyMode: VoiceReplyMode;
  memoryEnabled: boolean;
  humanTransferEnabled: boolean;
};

function toDraft(config: AgentConfig): Draft {
  return {
    aiEnabled: config.aiEnabled,
    allowAutoReply: config.allowAutoReply,
    systemPrompt: config.systemPrompt ?? "",
    name: config.identity?.name ?? "",
    description: config.identity?.description ?? "",
    persona: config.identity?.persona ?? "",
    objective: config.behavior?.objective ?? "",
    tone: config.behavior?.tone ?? "",
    rules: (config.behavior?.rules ?? []).join("\n"),
    instructions: (config.behavior?.instructions ?? []).join("\n"),
    model: config.model ?? "",
    temperature: config.temperature == null ? "" : String(config.temperature),
    maxTokens: config.maxTokens == null ? "" : String(config.maxTokens),
    cooldownMinutes: config.cooldownMinutes,
    maxChars: config.maxChars,
    voiceReplyMode: config.voiceReplyMode ?? "MIRROR",
    memoryEnabled: config.conversation?.memory.enabled ?? false,
    humanTransferEnabled: config.tools?.humanTransferEnabled ?? false,
  };
}

const orNull = (value: string) => (value.trim() === "" ? null : value.trim());
const lines = (value: string) =>
  value
    .split("\n")
    .map((line) => line.replace(/^\s*[-•*]\s*/, "").trim())
    .filter(Boolean);

function toRequest(draft: Draft): AgentConfigRequest {
  return {
    aiEnabled: draft.aiEnabled,
    allowAutoReply: draft.allowAutoReply,
    systemPrompt: orNull(draft.systemPrompt),
    model: orNull(draft.model),
    temperature: draft.temperature === "" ? null : Number(draft.temperature),
    maxTokens: draft.maxTokens === "" ? null : Number(draft.maxTokens),
    cooldownMinutes: draft.cooldownMinutes,
    maxChars: draft.maxChars,
    voiceReplyMode: draft.voiceReplyMode,
    identity: {
      name: orNull(draft.name),
      description: orNull(draft.description),
      persona: orNull(draft.persona),
    },
    behavior: {
      objective: orNull(draft.objective),
      tone: orNull(draft.tone),
      rules: lines(draft.rules),
      instructions: lines(draft.instructions),
    },
    memoryEnabled: draft.memoryEnabled,
    humanTransferEnabled: draft.humanTransferEnabled,
  };
}

function Section({
  title,
  description,
  children,
}: {
  title: string;
  description: string;
  children: ReactNode;
}) {
  return (
    <Card>
      <CardHeader>
        <CardTitle>{title}</CardTitle>
        <CardDescription>{description}</CardDescription>
      </CardHeader>
      <CardContent className="space-y-4">{children}</CardContent>
    </Card>
  );
}

function ToggleRow({
  id,
  label,
  hint,
  checked,
  onChange,
}: {
  id: string;
  label: string;
  hint: string;
  checked: boolean;
  onChange: (checked: boolean) => void;
}) {
  return (
    <div className="flex items-center justify-between gap-4">
      <div>
        <Label htmlFor={id} className="text-base">
          {label}
        </Label>
        <p className="text-sm text-muted-foreground">{hint}</p>
      </div>
      <Switch id={id} checked={checked} onCheckedChange={onChange} />
    </div>
  );
}

export default function AgentConfigPage() {
  const { canManageAgentConfig } = useAiPermissions();
  const configQuery = useAgentConfig(canManageAgentConfig);
  const updateConfig = useUpdateAgentConfig();
  const { user } = useAuth();
  const typesQuery = useAppointmentTypes(user?.companyId ?? null);
  const agendaReady = (typesQuery.data ?? []).some((t) => t.active && t.hostIds.length > 0);

  const config = configQuery.data;
  const initial = useMemo(() => (config ? toDraft(config) : null), [config]);
  const [draft, setDraft] = useState<Draft | null>(null);

  useEffect(() => {
    if (initial) {
      setDraft(initial);
    }
  }, [initial]);

  if (!canManageAgentConfig) {
    return (
      <div className="space-y-6">
        <PageTitle>Ajustes da empresa</PageTitle>
        <Skeleton className="h-64 w-full" />
        <p className="text-sm text-muted-foreground">
          Você não tem permissão para configurar o agente de IA desta empresa.
        </p>
      </div>
    );
  }

  if (configQuery.isLoading || !draft || !initial) {
    return (
      <div className="space-y-6">
        <PageTitle>Ajustes da empresa</PageTitle>
        <Skeleton className="h-64 w-full" />
      </div>
    );
  }

  const hasChanges = JSON.stringify(draft) !== JSON.stringify(initial);
  const set = <K extends keyof Draft>(key: K, value: Draft[K]) =>
    setDraft((d) => (d ? { ...d, [key]: value } : d));

  function handleSave() {
    if (draft) {
      updateConfig.mutate(toRequest(draft));
    }
  }

  return (
    <div className="space-y-6">
      <div>
        <PageTitle>Ajustes da empresa</PageTitle>
        <p className="text-sm text-muted-foreground">
          Ajustes que valem para todos os agentes da empresa. Dados da clínica, do paciente, agenda
          e histórico são buscados no CRM a cada resposta: não precisam ser escritos aqui.
        </p>
      </div>

      <Section
        title="Ativação"
        description="A IA só responde no WhatsApp quando o agente estiver ligado e a auto-resposta permitida."
      >
        <ToggleRow
          id="aiEnabled"
          label="Agente de IA ativo"
          hint="Liga/desliga o agente autônomo desta empresa."
          checked={draft.aiEnabled}
          onChange={(checked) => set("aiEnabled", checked)}
        />
        <ToggleRow
          id="allowAutoReply"
          label="Permitir auto-resposta no WhatsApp"
          hint="Sem esta permissão, o agente não responde sozinho a mensagens recebidas."
          checked={draft.allowAutoReply}
          onChange={(checked) => set("allowAutoReply", checked)}
        />
      </Section>

      <Section
        title="Quem o agente é"
        description="Nome, persona, objetivo, tom e regras ficam em cada agente da lista."
      >
        <p className="text-sm text-muted-foreground">
          Cada agente, inclusive o padrão, é configurado em Agentes de IA, com persona, intenções,
          base de conhecimento e testes. Esta página guarda só o que vale para todos os agentes.
        </p>
        <Button asChild variant="outline">
          <Link href={ROUTES.SETTINGS_AGENTS}>Abrir os agentes de IA</Link>
        </Button>
      </Section>

      <Section
        title="Ferramentas"
        description="Ações reais que o agente pode executar no CRM durante a conversa."
      >
        <div>
          <p className="text-base font-medium">Agenda</p>
          <p className="text-sm text-muted-foreground">
            Consultar horários livres e agendar. Fica disponível automaticamente quando há tipos de
            consulta ativos com profissional responsável.
          </p>
          {typesQuery.isSuccess && !agendaReady && (
            <div
              role="alert"
              className="mt-2 flex gap-2 rounded-md border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900 dark:border-amber-700 dark:bg-amber-950 dark:text-amber-200"
            >
              <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden />
              <p>
                O agente não consegue marcar horários: cadastre um tipo de consulta ativo com
                profissional responsável e o horário de trabalho dele.{" "}
                <Link href="/settings/agenda" className="font-medium underline">
                  Configurar agenda
                </Link>
              </p>
            </div>
          )}
        </div>
        <div>
          <p className="text-base font-medium">Funil de vendas</p>
          <p className="text-sm text-muted-foreground">
            Abrir a negociação, mover de etapa e marcar como perdida com o motivo. Fica disponível
            com o módulo Vendas ligado e um funil com etapas.
          </p>
        </div>
        <div>
          <p className="text-base font-medium">Catálogo e pedidos</p>
          <p className="text-sm text-muted-foreground">
            Consultar preço e estoque e lançar o pedido em Pedidos. Fica disponível com os módulos
            Catálogo e Vendas ligados; o estoque só conta com o módulo Estoque.
          </p>
        </div>
        <ToggleRow
          id="humanTransferEnabled"
          label="Transferência para humano"
          hint="O agente pode passar a conversa para a equipe; a IA para de responder nela até alguém devolver ao automático."
          checked={draft.humanTransferEnabled}
          onChange={(checked) => set("humanTransferEnabled", checked)}
        />
      </Section>

      <Section
        title="Modelo"
        description="Parâmetros de geração. Campos vazios usam o padrão do provedor."
      >
        <div className="grid gap-4 sm:grid-cols-3">
          <div className="space-y-2">
            <Label htmlFor="model">Modelo</Label>
            <Select
              value={draft.model || PROVIDER_DEFAULT}
              onValueChange={(v) => set("model", v === PROVIDER_DEFAULT ? "" : v)}
            >
              <SelectTrigger id="model" aria-label="Modelo">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value={PROVIDER_DEFAULT}>Padrão do provedor</SelectItem>
                {modelOptions(draft.model).map((m) => (
                  <SelectItem key={m} value={m}>
                    {m}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          <div className="space-y-2">
            <Label htmlFor="temperature">Temperatura</Label>
            <Input
              id="temperature"
              type="number"
              step="0.1"
              min={0}
              max={2}
              value={draft.temperature}
              onChange={(e) => set("temperature", e.target.value)}
              placeholder="Padrão do provedor"
            />
          </div>
          <div className="space-y-2">
            <Label htmlFor="maxTokens">Máximo de tokens</Label>
            <Input
              id="maxTokens"
              type="number"
              min={1}
              value={draft.maxTokens}
              onChange={(e) => set("maxTokens", e.target.value)}
              placeholder="Padrão do provedor"
            />
          </div>
        </div>
      </Section>

      <Section title="Conversação" description="Ritmo, tamanho e formato das respostas, e memória.">
        <div className="grid gap-4 sm:grid-cols-2">
          <div className="space-y-2">
            <Label htmlFor="cooldownMinutes">Cooldown (minutos)</Label>
            <Input
              id="cooldownMinutes"
              type="number"
              min={0}
              max={1440}
              value={draft.cooldownMinutes}
              onChange={(e) => set("cooldownMinutes", Number(e.target.value))}
            />
          </div>
          <div className="space-y-2">
            <Label htmlFor="maxChars">Limite máx. de caracteres da resposta</Label>
            <Input
              id="maxChars"
              type="number"
              min={1}
              max={5000}
              value={draft.maxChars}
              onChange={(e) => set("maxChars", Number(e.target.value))}
            />
          </div>
        </div>

        <div className="space-y-2">
          <Label htmlFor="voiceReplyMode">Responder em áudio</Label>
          <select
            id="voiceReplyMode"
            className="flex h-10 w-full rounded-md border border-input bg-background px-3 py-2 text-sm"
            value={draft.voiceReplyMode}
            onChange={(e) => set("voiceReplyMode", e.target.value as VoiceReplyMode)}
          >
            <option value="MIRROR">Quando o paciente mandar áudio (recomendado)</option>
            <option value="NEVER">Nunca — sempre texto</option>
            <option value="ALWAYS">Sempre em áudio</option>
          </select>
          <p className="text-xs text-muted-foreground">
            Respostas em áudio custam mais (cerca de R$ 0,04 cada). Datas, horários e valores também
            seguem por escrito.
          </p>
        </div>

        <ToggleRow
          id="memoryEnabled"
          label="Memória"
          hint="O agente guarda informações duradouras de pacientes cadastrados (ex.: prefere atendimento pela manhã) e as usa nos próximos atendimentos. Agenda e status continuam vindo do CRM."
          checked={draft.memoryEnabled}
          onChange={(checked) => set("memoryEnabled", checked)}
        />
      </Section>

      <div className="flex justify-end">
        <Button onClick={handleSave} disabled={updateConfig.isPending || !hasChanges}>
          {updateConfig.isPending ? (
            <>
              <Loader2 className="h-4 w-4 animate-spin" />
              Salvando...
            </>
          ) : (
            <>
              <Save className="h-4 w-4" />
              Salvar configuração
            </>
          )}
        </Button>
      </div>

      <AiCredentialsCard />

      <div className="space-y-4 border-t pt-6">
        <div>
          <h2 className="text-lg font-semibold">Governança do copiloto</h2>
          <p className="text-sm text-muted-foreground">
            Saldo compartilhado de IA, teto do pipeline, orientações extras e nota ao encerrar.
          </p>
        </div>
        <div className="grid gap-4 lg:grid-cols-2">
          <AiWalletCard canManage />
          <AiGovernanceCard />
        </div>
      </div>
    </div>
  );
}
