"use client";

import { useState, useEffect } from "react";
import { ChevronLeft, ChevronRight, Search } from "lucide-react";
import { ScrollArea } from "@/components/ui/scroll-area";
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from "@/components/ui/tooltip";
import { Sheet, SheetContent, SheetTitle } from "@/components/ui/sheet";
import { NotificationBell } from "@/features/communication/notifications/components/NotificationBell";
import { t } from "@/i18n";
import { useSidebar } from "@/stores/sidebar.store";
import { useMediaQuery } from "@/hooks/useMediaQuery";
import { cn } from "@/lib/utils";
import { GoToDialog } from "./GoToDialog";
import type { MenuBadges } from "./menuBadges";
import { NAVIGATION } from "./navigation";
import { SidebarBrand } from "./SidebarBrand";
import { SidebarGroup } from "./SidebarGroup";
import { NAV_ROW } from "./sidebarStyles";
import { useMenuBadges } from "./useMenuBadges";
import { UserMenu } from "./UserMenu";
import * as VisuallyHidden from "@radix-ui/react-visually-hidden";

function SearchButton({ collapsed, onClick }: { collapsed: boolean; onClick: () => void }) {
  if (collapsed) {
    return (
      <Tooltip>
        <TooltipTrigger asChild>
          <button
            type="button"
            aria-label={t("nav.goTo")}
            onClick={onClick}
            className={cn(NAV_ROW, "justify-center px-2")}
          >
            <Search className="h-5 w-5" />
          </button>
        </TooltipTrigger>
        <TooltipContent side="right">{t("nav.goTo")} (Ctrl K)</TooltipContent>
      </Tooltip>
    );
  }
  return (
    <button
      type="button"
      onClick={onClick}
      className={cn(NAV_ROW, "border border-white/15 font-normal")}
    >
      <Search className="h-4 w-4 shrink-0" />
      <span className="flex-1 text-left">{t("nav.goTo")}</span>
      <kbd className="font-sans text-xs text-slate-400">Ctrl K</kbd>
    </button>
  );
}

type SidebarContentProps = {
  collapsed: boolean;
  badges: MenuBadges;
  onSearch: () => void;
  onNavClick?: () => void;
  /** Usuário e sino no rodapé (no celular eles ficam no topo da tela). */
  showUser?: boolean;
};

function SidebarContent({
  collapsed,
  badges,
  onSearch,
  onNavClick,
  showUser = false,
}: SidebarContentProps) {
  const groups = (pinned: boolean) =>
    NAVIGATION.filter((group) => !!group.pinned === pinned).map((group) => (
      <SidebarGroup
        key={group.title ?? "pinned"}
        group={group}
        collapsed={collapsed}
        badges={badges}
        onNavClick={onNavClick}
      />
    ));

  return (
    <TooltipProvider delayDuration={0}>
      <div className="flex h-full flex-col">
        <SidebarBrand collapsed={collapsed} onNavClick={onNavClick} />

        <div className="px-2 pb-2">
          <SearchButton collapsed={collapsed} onClick={onSearch} />
        </div>

        {/* Navigation */}
        <ScrollArea className="min-h-0 flex-1">
          <nav aria-label="Menu principal" className="space-y-1 px-2 pb-2">
            {groups(false)}
          </nav>
        </ScrollArea>

        {/* Footer */}
        <div className="mx-2 space-y-1 border-t border-white/10 py-2">
          {groups(true)}
          {showUser && (
            <div className={cn("flex items-center gap-1", collapsed && "flex-col")}>
              <UserMenu placement="sidebar" collapsed={collapsed} />
              <NotificationBell placement="sidebar" />
            </div>
          )}
        </div>
      </div>
    </TooltipProvider>
  );
}

export function Sidebar() {
  const { collapsed, toggle, mobileOpen, setMobileOpen } = useSidebar();
  const [mounted, setMounted] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);
  const badges = useMenuBadges();
  // Tela média (meia tela, tablet deitado): o menu fica só com ícones para o conteúdo caber.
  const medium = useMediaQuery("(max-width: 1279px)");

  useEffect(() => {
    setMounted(true);
  }, []);

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && !e.shiftKey && !e.altKey && e.key?.toLowerCase() === "k") {
        e.preventDefault();
        setSearchOpen((open) => !open);
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, []);

  const effectiveCollapsed = mounted ? collapsed || medium : false;
  const ToggleIcon = effectiveCollapsed ? ChevronRight : ChevronLeft;

  return (
    <>
      {/* Desktop Sidebar */}
      <aside
        className={cn(
          "relative z-30 hidden h-dvh shrink-0 flex-col bg-gradient-to-b from-slate-800 to-slate-900 text-white transition-all duration-crm-default ease-in-out lg:flex",
          effectiveCollapsed ? "w-16" : "w-64",
        )}
      >
        <button
          type="button"
          hidden={medium}
          onClick={toggle}
          aria-label={effectiveCollapsed ? t("nav.expand") : t("nav.collapse")}
          className="absolute -right-3 top-4 z-10 flex h-6 w-6 items-center justify-center rounded-full border border-white/20 bg-slate-800 text-slate-300 shadow transition-colors hover:bg-slate-700 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-crm-secondary-indigo"
        >
          <ToggleIcon className="h-3.5 w-3.5" />
        </button>
        <SidebarContent
          collapsed={effectiveCollapsed}
          badges={badges}
          onSearch={() => setSearchOpen(true)}
          showUser
        />
      </aside>

      {/* Mobile Sidebar */}
      <Sheet open={mobileOpen} onOpenChange={setMobileOpen}>
        <SheetContent
          side="left"
          className="w-64 border-none bg-gradient-to-b from-slate-800 to-slate-900 p-0 text-white"
        >
          <VisuallyHidden.Root>
            <SheetTitle>Menu</SheetTitle>
          </VisuallyHidden.Root>
          <SidebarContent
            collapsed={false}
            badges={badges}
            onSearch={() => {
              setMobileOpen(false);
              setSearchOpen(true);
            }}
            onNavClick={() => setMobileOpen(false)}
          />
        </SheetContent>
      </Sheet>

      <GoToDialog open={searchOpen} onOpenChange={setSearchOpen} />
    </>
  );
}
