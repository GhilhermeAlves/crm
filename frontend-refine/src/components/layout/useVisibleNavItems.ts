"use client";

import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useActiveCompanyModules } from "@/features/identity/modules/hooks/useCompanyModules";
import { segmentHasPatients } from "@/features/identity/modules/types/modules.types";
import type { NavItem } from "./navigation";

/** Filtro do menu: só os itens e subitens liberados para o usuário e a empresa. */
export function useVisibleNavItems() {
  const { permissions, roles } = useAuth();
  const isPlatformAdmin = roles.includes("SUPER_ADMIN");
  const { isEnabled: isModuleEnabled, segment } = useActiveCompanyModules();

  const hasPermission = (permission?: string) => {
    if (!permission) return true;
    // UX apenas: sem permissões de negócio carregadas (CurrentUser ainda não
    // está disponível via endpoint público), mantém tudo visível. A autorização
    // final é sempre validada pelo backend. Vira gating real no Sprint 4.
    if (!permissions || permissions.length === 0) return true;
    return permissions.includes(permission);
  };

  return (items: NavItem[]): NavItem[] =>
    items
      .filter((item) => !item.crmAdminOnly || isPlatformAdmin)
      .filter((item) => hasPermission(item.permission))
      // Módulos da empresa (V104): enquanto carregam, tudo aparece.
      .filter((item) => !item.module || isModuleEnabled(item.module))
      .filter((item) => !item.groupModule || isModuleEnabled(item.groupModule))
      .map((item) =>
        item.children
          ? {
              ...item,
              children: item.children
                .filter(
                  (child) =>
                    (!child.crmAdminOnly || isPlatformAdmin) &&
                    !(child.hiddenForPatients && segmentHasPatients(segment)) &&
                    hasPermission(child.permission) &&
                    (!child.module || isModuleEnabled(child.module)),
                )
                .map((child) =>
                  child.patientsLabel && isModuleEnabled("PATIENTS")
                    ? { ...child, label: child.patientsLabel }
                    : child,
                ),
            }
          : item,
      )
      // Item que só agrupa submenus some quando nenhum deles é permitido.
      .filter((item) => !item.children || item.children.length > 0);
}
