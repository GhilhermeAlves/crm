"use client";

import { createContext, useCallback, useContext, useMemo, useState, type ReactNode } from "react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { Plus, Sparkles } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { ROUTES } from "@/lib/constants";
import { cn } from "@/lib/utils";
import { useAiPermissions, useAiWallet } from "@/features/automation/ai/hooks/useAi";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAssistantToday } from "../hooks/useAssistant";
import { money } from "../lib/format";

type Shell = {
  /** Muda a cada "Nova conversa": a tela da conversa recomeça vazia. */
  resetKey: number;
  /** Conversa aberta por último, para a aba Conversa voltar a ela. */
  setLastConversation: (id: string | null) => void;
};

const ShellContext = createContext<Shell>({ resetKey: 0, setLastConversation: () => {} });

export const useAssistantShell = () => useContext(ShellContext);

const OTHER_TABS = [
  { label: "Hoje", href: `${ROUTES.ASSISTANT}/hoje` },
  { label: "Para crescer", href: `${ROUTES.ASSISTANT}/para-crescer` },
  { label: "Relatório", href: `${ROUTES.ASSISTANT}/relatorio` },
];

/** Cabeçalho das quatro abas do Assistente da conta. Ocupa toda a área da tela. */
export function AssistantShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { user } = useAuth();
  const { canChat } = useAiPermissions();
  const enabled = canChat && !!user?.companyId;
  const { data: wallet } = useAiWallet(enabled);
  const { data: today } = useAssistantToday(enabled);

  const [resetKey, setResetKey] = useState(0);
  const [lastConversation, setLastConversation] = useState<string | null>(null);
  const shell = useMemo(() => ({ resetKey, setLastConversation }), [resetKey]);

  const newConversation = useCallback(() => {
    setLastConversation(null);
    setResetKey((value) => value + 1);
    router.push(ROUTES.ASSISTANT);
  }, [router]);

  if (!enabled) {
    return (
      <div className="flex h-full w-full flex-col items-center justify-center gap-2 text-center">
        <Sparkles className="h-8 w-8 text-muted-foreground" />
        <p className="font-semibold">Assistente indisponível</p>
        <p className="text-sm text-muted-foreground">
          Você não tem permissão para usar o assistente. Fale com o administrador da empresa.
        </p>
      </div>
    );
  }

  const onOtherTab = OTHER_TABS.some((tab) => tab.href === pathname);
  const tabs = [
    {
      label: "Conversa",
      href: lastConversation ? `${ROUTES.ASSISTANT}/${lastConversation}` : ROUTES.ASSISTANT,
      active: !onOtherTab,
      badge: 0,
    },
    ...OTHER_TABS.map((tab) => ({
      ...tab,
      active: pathname === tab.href,
      badge: tab.label === "Hoje" ? (today?.cards.length ?? 0) : 0,
    })),
  ];

  return (
    <ShellContext.Provider value={shell}>
      <div className="flex h-full w-full min-w-0 max-w-none flex-1 flex-col gap-4">
        <header className="flex w-full shrink-0 flex-wrap items-center justify-between gap-x-6 gap-y-2 border-b">
          <div className="flex min-w-0 flex-wrap items-center gap-x-6 gap-y-2">
            <h1 className="flex items-center gap-2 py-2 text-lg font-semibold">
              <Sparkles className="h-5 w-5 text-primary" />
              Assistente da conta
            </h1>
            <nav aria-label="Abas do assistente" className="flex gap-1 overflow-x-auto">
              {tabs.map((tab) => (
                <Link
                  key={tab.label}
                  href={tab.href}
                  aria-current={tab.active ? "page" : undefined}
                  className={cn(
                    "-mb-px flex items-center gap-1.5 whitespace-nowrap border-b-2 px-3 py-2.5 text-sm font-medium",
                    tab.active
                      ? "border-primary text-primary"
                      : "border-transparent text-muted-foreground hover:text-foreground",
                  )}
                >
                  {tab.label}
                  {tab.badge > 0 && (
                    <Badge className="h-5 min-w-5 justify-center px-1.5 text-[10px]">
                      {tab.badge}
                    </Badge>
                  )}
                </Link>
              ))}
            </nav>
          </div>
          <div className="flex items-center gap-3 py-1">
            {wallet && (
              <p className="text-xs text-muted-foreground">
                Você hoje no assistente:{" "}
                <span className="font-semibold text-foreground">
                  {money(wallet.todayUserSpentBrl)}
                </span>
              </p>
            )}
            <Button variant="outline" size="sm" onClick={newConversation}>
              <Plus className="mr-1 h-4 w-4" />
              Nova conversa
            </Button>
          </div>
        </header>
        <div className="flex min-h-0 w-full min-w-0 flex-1 flex-col overflow-y-auto">
          {children}
        </div>
      </div>
    </ShellContext.Provider>
  );
}
