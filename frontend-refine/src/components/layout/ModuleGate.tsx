"use client";

import { type ReactNode } from "react";
import { usePathname } from "next/navigation";
import { useActiveCompanyModules } from "@/features/identity/modules/hooks/useCompanyModules";
import type { CompanyModuleName } from "@/features/identity/modules/types/modules.types";
import { APP_PAGES, childForSegment, NAVIGATION, SETTINGS_NAV_ITEMS } from "./navigation";

const matches = (pathname: string, href: string) =>
  pathname === href || pathname.startsWith(href + "/");

/** Módulo exigido pela rota, a partir dos itens do menu (e seus submenus). */
export function moduleForPath(
  pathname: string,
  segment?: string | null,
): CompanyModuleName | undefined {
  // Submenu com módulo próprio (ex.: Migração de dados em Minha Empresa) vence o item.
  for (const group of [...NAVIGATION, { items: SETTINGS_NAV_ITEMS }, { items: APP_PAGES }]) {
    for (const item of group.items) {
      // O subitem que repete o endereço do item (Pessoas) não responde pelas páginas abaixo dele:
      // /people/:id é a ficha comum de pacientes, fornecedores e funcionários.
      const child = item.children
        ?.map((c) => childForSegment(c, segment))
        .find((c) => c.module && c.href !== item.href && matches(pathname, c.href));
      if (child?.module) return child.module;
    }
  }
  for (const group of [...NAVIGATION, { items: SETTINGS_NAV_ITEMS }, { items: APP_PAGES }]) {
    for (const item of group.items) {
      if (!item.module) continue;
      const hrefs = [item.href, ...(item.children?.map((child) => child.href) ?? [])];
      if (hrefs.some((href) => matches(pathname, href))) return item.module;
    }
  }
  return undefined;
}

/** Bloqueia a página de um módulo desligado para a empresa (acesso direto pela URL). */
export function ModuleGate({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const { isEnabled, segment } = useActiveCompanyModules();
  const required = moduleForPath(pathname, segment);

  if (required && !isEnabled(required)) {
    return (
      <div className="flex h-full items-center justify-center p-6 text-center">
        <div className="space-y-1">
          <p className="font-medium">Módulo não habilitado para esta empresa</p>
          <p className="text-sm text-muted-foreground">
            Fale com o administrador da plataforma para liberar este módulo.
          </p>
        </div>
      </div>
    );
  }
  return <>{children}</>;
}
