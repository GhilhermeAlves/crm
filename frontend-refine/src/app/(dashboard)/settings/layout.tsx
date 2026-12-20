"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { ArrowLeft } from "lucide-react";
import { ROUTES } from "@/lib/constants";
import { cn } from "@/lib/utils";
import { findSettingsTab, useSettingsSections } from "@/components/layout/useSettingsSections";

/**
 * Dentro de uma seção de Configurações mostra o caminho de volta e as abas da
 * seção (que antes eram submenus do menu lateral).
 */
export default function SettingsLayout({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const sections = useSettingsSections();
  const current = pathname === ROUTES.SETTINGS ? undefined : findSettingsTab(sections, pathname);

  if (!current) return <>{children}</>;

  const { section, href: activeHref } = current;
  return (
    <div className="space-y-4">
      <div className="space-y-2">
        <Link
          href={ROUTES.SETTINGS}
          className="inline-flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground"
        >
          <ArrowLeft className="h-4 w-4" />
          Configurações
          <span className="text-muted-foreground/60">/</span>
          <span className="font-medium text-foreground">{section.label}</span>
        </Link>
        {section.tabs.length > 1 && (
          <nav
            aria-label={`Abas de ${section.label}`}
            className="overflow-x-auto overflow-y-hidden border-b"
          >
            <div className="flex min-w-max gap-1">
              {section.tabs.map((tab) => (
                <Link
                  key={tab.href}
                  href={tab.href}
                  aria-current={tab.href === activeHref ? "page" : undefined}
                  className={cn(
                    "-mb-px border-b-2 px-3 py-2 text-sm transition-colors",
                    tab.href === activeHref
                      ? "border-primary font-medium text-foreground"
                      : "border-transparent text-muted-foreground hover:text-foreground",
                  )}
                >
                  {tab.label}
                </Link>
              ))}
            </div>
          </nav>
        )}
      </div>
      {children}
    </div>
  );
}
