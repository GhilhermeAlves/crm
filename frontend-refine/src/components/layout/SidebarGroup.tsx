"use client";

import { useEffect, useRef } from "react";
import { usePathname } from "next/navigation";
import { ChevronDown, LayoutGrid } from "lucide-react";
import { cn } from "@/lib/utils";
import { useSidebarStore } from "@/stores/sidebar.store";
import { NAVIGATION, type NavGroup, type NavItem } from "./navigation";
import { groupBadge, type MenuBadges } from "./menuBadges";
import { MenuBadgeMark } from "./MenuBadgeMark";
import { SidebarFlyout } from "./SidebarFlyout";
import { SidebarItem } from "./SidebarItem";
import { NAV_ROW } from "./sidebarStyles";
import { useVisibleNavItems } from "./useVisibleNavItems";

type SidebarGroupProps = {
  group: NavGroup;
  collapsed: boolean;
  badges?: MenuBadges;
  onNavClick?: () => void;
};

const NO_BADGES: MenuBadges = {};

const isPathActive = (pathname: string, href: string) =>
  pathname === href || pathname.startsWith(href + "/");

/** O grupo contém a página aberta (item ou subitem). */
export function groupHasActive(items: NavItem[], pathname: string): boolean {
  return items.some(
    (item) =>
      isPathActive(pathname, item.href) ||
      item.children?.some((child) => isPathActive(pathname, child.href)),
  );
}

export function SidebarGroup({
  group,
  collapsed,
  badges = NO_BADGES,
  onNavClick,
}: SidebarGroupProps) {
  const pathname = usePathname();
  const visibleItems = useVisibleNavItems()(group.items);
  const title = group.title;
  const isExpanded = useSidebarStore((s) => !!title && s.openGroup === title);
  const setOpenGroup = useSidebarStore((s) => s.setOpenGroup);

  const containsActive = groupHasActive(visibleItems, pathname);
  // Ao entrar no portal todos os grupos começam fechados; depois, ao navegar
  // para outra página, o grupo dela se abre.
  const firstPathRef = useRef(pathname);
  useEffect(() => {
    if (!title || !containsActive || pathname === firstPathRef.current) return;
    // Página em dois grupos (ex.: Agenda): continua aberto o que a pessoa usou.
    const openGroup = useSidebarStore.getState().openGroup;
    const open = NAVIGATION.find((g) => g.title && g.title === openGroup);
    if (open && groupHasActive(open.items, pathname)) return;
    setOpenGroup(title);
  }, [containsActive, pathname, title, setOpenGroup]);

  if (visibleItems.length === 0) return null;

  const GroupIcon = group.icon ?? LayoutGrid;

  // Barra recolhida: um ícone por grupo, que abre o menu do grupo ao lado.
  if (collapsed && title) {
    return (
      <SidebarFlyout
        title={title}
        icon={GroupIcon}
        items={visibleItems}
        badges={badges}
        active={containsActive}
        isPathActive={(href) => isPathActive(pathname, href)}
        onNavigate={() => {
          setOpenGroup(title);
          onNavClick?.();
        }}
      />
    );
  }

  return (
    <div>
      {title && (
        <button
          type="button"
          onClick={() => setOpenGroup(isExpanded ? null : title)}
          aria-expanded={isExpanded}
          className={cn(NAV_ROW, containsActive && "text-white")}
        >
          <GroupIcon className="h-4 w-4 shrink-0" />
          <span className="flex-1 text-left">{title}</span>
          {/* Aberto, cada item já mostra o seu contador. */}
          {!isExpanded && <MenuBadgeMark badge={groupBadge(visibleItems, badges)} />}
          <ChevronDown
            className={cn("h-3.5 w-3.5 shrink-0 transition-transform", !isExpanded && "-rotate-90")}
          />
        </button>
      )}
      {(!title || isExpanded) && (
        <div className={cn("space-y-0.5", title && "mt-0.5 pl-4")}>
          {visibleItems.map((item) => (
            <SidebarItem
              key={item.href}
              item={item}
              collapsed={collapsed}
              badge={badges[item.href]}
              onNavClick={onNavClick}
            />
          ))}
        </div>
      )}
    </div>
  );
}
