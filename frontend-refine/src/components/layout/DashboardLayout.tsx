"use client";

import { type ReactNode } from "react";
import { usePathname } from "next/navigation";
import { ROUTES } from "@/lib/constants";
import { cn } from "@/lib/utils";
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
  // Conversas ocupa a tela toda: os painéis rolam por dentro, não a página.
  const fullScreen = usePathname() === ROUTES.INBOX;
  return (
    <div className="flex h-dvh overflow-hidden">
      <Sidebar />
      <div className="flex flex-1 flex-col overflow-hidden">
        {/* O topo continua no tablet e no celular, onde fica o botão do menu. */}
        <div className={cn(fullScreen && "lg:hidden")}>
          <Header />
        </div>
        <PastDueBanner />
        {/* Folga para o botão flutuante do Léo: embaixo no celular/tablet (largura toda), à direita no computador. */}
        <main
          className={cn(
            "min-h-0 flex-1",
            fullScreen ? "overflow-hidden p-2" : "overflow-y-auto p-4 pb-24 lg:p-6 lg:pr-24",
          )}
        >
          <ModuleGate>{children}</ModuleGate>
        </main>
      </div>
      {isEnabled("ASSISTANT") && <AiAssistantLauncher />}
    </div>
  );
}
