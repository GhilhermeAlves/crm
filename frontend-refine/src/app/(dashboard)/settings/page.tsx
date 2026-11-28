"use client";

import Link from "next/link";
import { ChevronRight } from "lucide-react";
import { Card, CardContent } from "@/components/ui/card";
import { PageTitle } from "@/components/common/PageTitle";
import { useSettingsSections } from "@/components/layout/useSettingsSections";
import { cn } from "@/lib/utils";

/** Página única de Configurações: um cartão por seção, com atalho para cada aba. */
export default function SettingsPage() {
  const sections = useSettingsSections();

  return (
    <div className="space-y-6">
      <div className="space-y-1">
        <PageTitle>Configurações</PageTitle>
        <p className="text-sm text-muted-foreground">
          Ajustes da empresa, da equipe, da agenda e dos canais de atendimento.
        </p>
      </div>

      {sections.length === 0 ? (
        <p className="py-12 text-center text-sm text-muted-foreground">
          Você não tem acesso a nenhuma configuração. Fale com o administrador da empresa.
        </p>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {sections.map((section) => {
            const Icon = section.icon;
            return (
              <Card
                key={section.label}
                accent={section.tone.accent}
                className="h-full transition-transform hover:-translate-y-1 hover:shadow-crm-lg"
              >
                <CardContent className="flex h-full flex-col gap-3 p-5">
                  <Link href={section.tabs[0].href} className="group flex items-start gap-3">
                    <div
                      className={cn(
                        "flex h-10 w-10 shrink-0 items-center justify-center rounded-lg text-white shadow-crm-sm",
                        section.tone.iconGradient,
                      )}
                    >
                      <Icon className="h-5 w-5" />
                    </div>
                    <div className="min-w-0 flex-1">
                      <p className="flex items-center gap-1 font-semibold">
                        {section.label}
                        <ChevronRight className="h-4 w-4 opacity-0 transition-opacity group-hover:opacity-100" />
                      </p>
                      <p className="text-sm text-muted-foreground">{section.description}</p>
                    </div>
                  </Link>
                  {section.tabs.length > 1 && (
                    <div className="mt-auto flex flex-wrap gap-1.5">
                      {section.tabs.map((tab) => (
                        <Link
                          key={tab.href}
                          href={tab.href}
                          className="rounded-full border bg-background/60 px-2.5 py-0.5 text-xs text-muted-foreground hover:text-foreground"
                        >
                          {tab.label}
                        </Link>
                      ))}
                    </div>
                  )}
                </CardContent>
              </Card>
            );
          })}
        </div>
      )}
    </div>
  );
}
