"use client";

import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import type { LucideIcon } from "lucide-react";
import { cn } from "@/lib/utils";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import type { NavItem } from "./navigation";
import { groupBadge, type MenuBadge, type MenuBadges } from "./menuBadges";
import { MenuBadgeDot, MenuBadgeMark } from "./MenuBadgeMark";
import { NAV_ACTIVE, NAV_ROW } from "./sidebarStyles";
import { SubmenuToggle } from "./SubmenuToggle";

/** Tempo para o mouse atravessar do ícone até o submenu sem ele fechar. */
const CLOSE_DELAY_MS = 120;

type SidebarFlyoutProps = {
  title: string;
  icon: LucideIcon;
  items: NavItem[];
  badges: MenuBadges;
  active: boolean;
  isPathActive: (href: string) => boolean;
  onNavigate: () => void;
};

function FlyoutItem({
  item,
  badge,
  active,
  onNavigate,
}: {
  item: NavItem;
  badge?: MenuBadge;
  active: boolean;
  onNavigate: () => void;
}) {
  const [submenuOpen, setSubmenuOpen] = useState(true);
  const Icon = item.icon;
  const hasChildren = !!item.children?.length;
  return (
    <div>
      <div className="relative">
        <Link
          href={item.href}
          onClick={onNavigate}
          className={cn(NAV_ROW, active && NAV_ACTIVE, hasChildren && "pr-10")}
        >
          <Icon className="h-4 w-4 shrink-0" />
          <span className="flex-1">{item.label}</span>
          <MenuBadgeMark badge={badge} />
        </Link>
        {hasChildren && (
          <SubmenuToggle
            label={item.label}
            open={submenuOpen}
            onToggle={() => setSubmenuOpen((prev) => !prev)}
          />
        )}
      </div>
      {submenuOpen &&
        item.children?.map((child) => (
          <Link
            key={child.href}
            href={child.href}
            onClick={onNavigate}
            className={cn(NAV_ROW, "py-1.5 pl-10 text-xs")}
          >
            {child.label}
          </Link>
        ))}
    </div>
  );
}

/** Grupo com a barra recolhida: o submenu abre com o mouse, o clique ou o teclado. */
export function SidebarFlyout({
  title,
  icon: GroupIcon,
  items,
  badges,
  active,
  isPathActive,
  onNavigate,
}: SidebarFlyoutProps) {
  const [open, setOpen] = useState(false);
  // Aberto pelo mouse, o submenu não pode roubar o foco de quem está digitando.
  const openedByHover = useRef(false);
  const closeTimer = useRef<ReturnType<typeof setTimeout>>();
  const badge = groupBadge(items, badges);

  useEffect(() => () => clearTimeout(closeTimer.current), []);

  const handleEnter = (e: React.PointerEvent) => {
    if (e.pointerType === "touch") return;
    clearTimeout(closeTimer.current);
    if (open) return;
    openedByHover.current = true;
    setOpen(true);
  };
  const handleLeave = (e: React.PointerEvent) => {
    if (e.pointerType === "touch") return;
    clearTimeout(closeTimer.current);
    closeTimer.current = setTimeout(() => setOpen(false), CLOSE_DELAY_MS);
  };
  const handleClick = (e: React.MouseEvent) => {
    // O mouse já abriu: o clique mantém aberto em vez de fechar.
    if (open && openedByHover.current) {
      e.preventDefault();
      return;
    }
    openedByHover.current = false;
  };
  const navigate = () => {
    clearTimeout(closeTimer.current);
    setOpen(false);
    onNavigate();
  };
  const keepFocus = (e: Event) => {
    if (openedByHover.current) e.preventDefault();
  };

  return (
    <Popover open={open} onOpenChange={setOpen}>
      <PopoverTrigger asChild>
        <button
          type="button"
          aria-label={badge ? `Menu ${title}: ${badge.label}` : `Menu ${title}`}
          onPointerEnter={handleEnter}
          onPointerLeave={handleLeave}
          onClick={handleClick}
          className={cn(NAV_ROW, "justify-center px-2", active && NAV_ACTIVE)}
        >
          <span className="relative">
            <GroupIcon className="h-5 w-5 shrink-0" />
            <MenuBadgeDot badge={badge} />
          </span>
        </button>
      </PopoverTrigger>
      <PopoverContent
        side="right"
        align="start"
        sideOffset={8}
        collisionPadding={8}
        aria-label={title}
        onPointerEnter={handleEnter}
        onPointerLeave={handleLeave}
        onOpenAutoFocus={keepFocus}
        onCloseAutoFocus={keepFocus}
        className="max-h-[80vh] w-60 overflow-y-auto rounded-xl border-white/10 bg-slate-800 p-2 text-white"
      >
        <p className="px-3 py-1 text-xs font-semibold text-slate-400">{title}</p>
        {items.map((item) => (
          <FlyoutItem
            key={item.href}
            item={item}
            badge={badges[item.href]}
            active={isPathActive(item.href)}
            onNavigate={navigate}
          />
        ))}
      </PopoverContent>
    </Popover>
  );
}
