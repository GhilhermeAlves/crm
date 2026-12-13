import { Badge } from "@/components/ui/badge";
import { cn } from "@/lib/utils";
import { STATUS_LABELS, type AgentStatus } from "../types/agents.types";

const STYLES: Record<AgentStatus, string> = {
  LIGADO: "border-emerald-200 bg-emerald-50 text-emerald-700",
  SO_EM_FLUXOS: "border-sky-200 bg-sky-50 text-sky-700",
  PAUSADO: "border-amber-200 bg-amber-50 text-amber-700",
  RASCUNHO: "border-slate-200 bg-slate-50 text-slate-600",
};

/** Status do agente: Ligado, Só em fluxos, Pausado ou Rascunho. */
export function AgentStatusBadge({ status }: { status: AgentStatus }) {
  return (
    <Badge variant="outline" className={cn("font-medium", STYLES[status])}>
      {STATUS_LABELS[status]}
    </Badge>
  );
}

/** Status efetivo: agentes sem a configuração da V203 usam o liga/desliga antigo. */
export function statusOf(agent: { active: boolean; settings: { status: AgentStatus } | null }) {
  return agent.settings?.status ?? (agent.active ? "LIGADO" : "PAUSADO");
}
