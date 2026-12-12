"use client";

import Link from "next/link";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useMyCompanies } from "@/features/identity/auth/hooks/useAuthMutations";
import { ROUTES } from "@/lib/constants";
import { cn } from "@/lib/utils";

type SidebarBrandProps = { collapsed: boolean; onNavClick?: () => void };

/** Topo do menu: nome da empresa (ou da pessoa); recolhido, só a primeira letra. */
export function SidebarBrand({ collapsed, onNavClick }: SidebarBrandProps) {
  const { user } = useAuth();
  const { data: companies } = useMyCompanies(!!user?.companyId);
  const company = companies?.find((c) => c.companyId === user?.companyId)?.name?.trim();
  const name = company || user?.name?.trim() || "CRM";

  return (
    <div className={cn("flex h-14 shrink-0 items-center px-4", collapsed && "justify-center px-0")}>
      <Link
        href={ROUTES.DASHBOARD}
        onClick={onNavClick}
        title={name}
        aria-label={name}
        className="flex min-w-0 items-center rounded-lg focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white"
      >
        {collapsed ? (
          <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-gradient-to-br from-crm-secondary-purple to-crm-secondary-indigo text-sm font-bold text-white">
            {Array.from(name)[0].toUpperCase()}
          </span>
        ) : (
          <span className="truncate text-lg font-bold text-white">{name}</span>
        )}
      </Link>
    </div>
  );
}
