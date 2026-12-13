"use client";

import { useSearchParams } from "next/navigation";
import { useAiPermissions } from "@/features/automation/ai/hooks/useAi";
import { AgentsPage } from "@/features/automation/agents/components/AgentsPage";

const TABS = ["agentes", "prontas", "conhecimento"] as const;
type Tab = (typeof TABS)[number];

/** Agentes de IA da empresa (um por número de WhatsApp), IAs prontas e base de conhecimento. */
export default function SettingsAgentsPage() {
  const { canManageAgentConfig } = useAiPermissions();
  const params = useSearchParams();
  const tabParam = params.get("tab");
  const tab = TABS.includes(tabParam as Tab) ? (tabParam as Tab) : undefined;
  if (!canManageAgentConfig) {
    return (
      <p className="py-12 text-center text-muted-foreground">
        Você não tem permissão para configurar agentes de IA (ai:agent-config).
      </p>
    );
  }
  return (
    <AgentsPage initialTab={tab} initialIntegration={params.get("integration") ?? undefined} />
  );
}
