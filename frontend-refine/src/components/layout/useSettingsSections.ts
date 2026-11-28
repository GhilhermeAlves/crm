"use client";

import { useMemo } from "react";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useActiveCompanyModules } from "@/features/identity/modules/hooks/useCompanyModules";
import { SETTINGS_SECTIONS, type SettingsSection } from "./navigation";

const matches = (pathname: string, href: string) =>
  pathname === href || pathname.startsWith(href + "/");

/** Seções de Configurações que o usuário pode ver, só com as abas liberadas. */
export function useSettingsSections(): SettingsSection[] {
  const { can, isPlatformAdmin } = useAuthorization();
  const { isEnabled } = useActiveCompanyModules();

  return useMemo(
    () =>
      SETTINGS_SECTIONS.filter(
        (section) => can(section.permission) && (!section.module || isEnabled(section.module)),
      )
        .map((section) => ({
          ...section,
          tabs: section.tabs.filter(
            (tab) =>
              (!tab.crmAdminOnly || isPlatformAdmin) &&
              can(tab.permission) &&
              (!tab.module || isEnabled(tab.module)),
          ),
        }))
        .filter((section) => section.tabs.length > 0),
    [can, isEnabled, isPlatformAdmin],
  );
}

/**
 * Seção e aba da página atual: a aba com o href mais longo que casa com o caminho
 * (ex.: /settings/company/users é Equipe, não Dados da empresa).
 */
export function findSettingsTab(sections: SettingsSection[], pathname: string) {
  let best: { section: SettingsSection; href: string } | undefined;
  for (const section of sections) {
    for (const tab of section.tabs) {
      if (matches(pathname, tab.href) && (!best || tab.href.length > best.href.length)) {
        best = { section, href: tab.href };
      }
    }
  }
  return best;
}
