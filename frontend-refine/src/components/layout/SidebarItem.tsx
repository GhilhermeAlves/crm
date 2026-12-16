"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { usePathname } from "next/navigation";
import { cn } from "@/lib/utils";
import { Tooltip, TooltipContent, TooltipTrigger } from "@/components/ui/tooltip";
import type { NavItem } from "./navigation";
import type { MenuBadge } from "./menuBadges";
import { MenuBadgeDot, MenuBadgeMark } from "./MenuBadgeMark";
import { NAV_ACTIVE, NAV_ROW } from "./sidebarStyles";
import { SubmenuToggle } from "./SubmenuToggle";

type SidebarItemProps = {
  item: NavItem;
  collapsed: boolean;
  badge?: MenuBadge;
  onNavClick?: () => void;
};

export function SidebarItem({ item, collapsed, badge, onNavClick }: SidebarItemProps) {
  const pathname = usePathname();
  const isActive = pathname === item.href || pathname.startsWith(item.href + "/");
  const Icon = item.icon;
  const hasChildren = !!item.children?.length;
  // Destaca o subitem de caminho mais específico (ex.: /anamnesis/123 → "Modelos de anamnese")
  const activeChildHref = item.children
    ?.filter((c) => pathname === c.href || pathname.startsWith(c.href + "/"))
    .sort((a, b) => b.href.length - a.href.length)[0]?.href;

  // O submenu acompanha a seção: abre ao entrar e fecha ao sair dela. Há subitens que moram
  // fora do endereço do pai (ex.: Integrações → WhatsApp por QR code).
  const inSection = isActive || !!activeChildHref;
  const [submenuOpen, setSubmenuOpen] = useState(inSection);
  useEffect(() => {
    setSubmenuOpen(inSection);
  }, [inSection]);

  const handleClick = (e: React.MouseEvent) => {
    if (hasChildren && isActive) {
      // Já está na seção: o clique só abre/fecha o submenu
      e.preventDefault();
      setSubmenuOpen((prev) => !prev);
      return;
    }
    onNavClick?.();
  };

  const navLink = (
    <Link
      href={item.href}
      onClick={handleClick}
      aria-expanded={hasChildren ? submenuOpen : undefined}
      aria-label={collapsed ? item.label : undefined}
      className={cn(
        NAV_ROW,
        isActive && NAV_ACTIVE,
        collapsed && "justify-center px-2",
        !collapsed && hasChildren && "pr-10",
      )}
    >
      <span className="relative">
        <Icon className={cn("shrink-0", collapsed ? "h-5 w-5" : "h-4 w-4")} />
        {collapsed && <MenuBadgeDot badge={badge} />}
      </span>
      {!collapsed && <span className="flex-1">{item.label}</span>}
      {!collapsed && <MenuBadgeMark badge={badge} />}
    </Link>
  );

  if (collapsed) {
    return (
      <Tooltip>
        <TooltipTrigger asChild>{navLink}</TooltipTrigger>
        <TooltipContent side="right">{item.label}</TooltipContent>
      </Tooltip>
    );
  }

  if (!item.children?.length) return <div>{navLink}</div>;

  // A seta é um botão à parte: recolhe ou abre os subitens sem trocar de página.
  const row = (
    <div className="relative">
      {navLink}
      <SubmenuToggle
        label={item.label}
        open={submenuOpen}
        onToggle={() => setSubmenuOpen((prev) => !prev)}
      />
    </div>
  );

  if (!submenuOpen) return <div>{row}</div>;

  return (
    <div>
      {row}
      <div className="ml-5 mt-0.5 space-y-0.5 border-l border-white/10 pl-3">
        {item.children.map((child) => {
          const childActive = child.href === activeChildHref;
          return (
            <Link
              key={child.href}
              href={child.href}
              onClick={onNavClick}
              className={cn(
                "block rounded-md px-2 py-1.5 text-xs text-slate-300 transition-colors hover:bg-purple-500/20 hover:text-white",
                "focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white",
                childActive && "bg-white/10 font-medium text-white",
              )}
            >
              {child.label}
            </Link>
          );
        })}
      </div>
    </div>
  );
}
