"use client";

import { useParams } from "next/navigation";
import { useAiPermissions } from "@/features/automation/ai/hooks/useAi";
import { AgentDetailPage } from "@/features/automation/agents/components/detail/AgentDetailPage";

/** Tela interna de configuração do agente de IA (7 abas). */
export default function SettingsAgentDetailPage() {
  const params = useParams();
  const { canManageAgentConfig } = useAiPermissions();
  if (!canManageAgentConfig) {
    return (
      <p className="py-12 text-center text-muted-foreground">
        Você não tem permissão para configurar agentes de IA (ai:agent-config).
      </p>
    );
  }
  return <AgentDetailPage id={params.id as string} />;
}
