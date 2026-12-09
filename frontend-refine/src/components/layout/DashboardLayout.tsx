"use client";

import { type ReactNode } from "react";
import { Sidebar } from "./Sidebar";
import { Header } from "./Header";
import { AiAssistantLauncher } from "@/features/automation/ai/components/AiAssistantLauncher";
import { useActiveCompanyModules } from "@/features/identity/modules/hooks/useCompanyModules";
import { ModuleGate } from "./ModuleGate";
import { useRecordRecentShortcut } from "./recentShortcuts";
import { PastDueBanner } from "@/features/billing/components/PastDueBanner";

type DashboardLayoutProps = {
  children: ReactNode;
};

export function DashboardLayout({ children }: DashboardLayoutProps) {
  const { isEnabled } = useActiveCompanyModules();
  useRecordRecentShortcut();
  return (
    <div className="flex h-dvh overflow-hidden">
      <Sidebar />
      <div className="flex flex-1 flex-col overflow-hidden">
        <Header />
        <PastDueBanner />
        {/* Margem direita maior: o botão flutuante do Léo não cobre as ações das tabelas. */}
        <main className="flex-1 overflow-y-auto p-4 pr-20 lg:p-6 lg:pr-24">
          <ModuleGate>{children}</ModuleGate>
        </main>
      </div>
      {isEnabled("ASSISTANT") && <AiAssistantLauncher />}
    </div>
  );
}
