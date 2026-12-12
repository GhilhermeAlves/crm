"use client";

import { Menu } from "lucide-react";
import { Button } from "@/components/ui/button";
import { UserMenu } from "@/components/layout/UserMenu";
import { ThemeToggle } from "@/components/common/ThemeToggle";
import { Breadcrumb } from "@/components/navigation/Breadcrumb";
import { QuickActionMenu } from "@/components/layout/QuickActionMenu";
import { useSidebar } from "@/stores/sidebar.store";
import { NotificationBell } from "@/features/communication/notifications/components/NotificationBell";

export function Header() {
  const { setMobileOpen } = useSidebar();

  return (
    <header className="relative flex h-14 items-center gap-4 border-b bg-card px-4 shadow-sm lg:px-6">
      <span
        aria-hidden="true"
        className="absolute inset-x-0 top-0 h-0.5 bg-gradient-to-r from-crm-secondary-purple via-crm-secondary-indigo to-crm-tertiary-cyan"
      />
      {/* Mobile menu button */}
      <Button
        variant="ghost"
        size="icon"
        className="h-9 w-9 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-crm-secondary-indigo lg:hidden"
        onClick={() => setMobileOpen(true)}
        aria-label="Abrir menu"
      >
        <Menu className="h-5 w-5" />
      </Button>

      {/* Quick Action */}
      <QuickActionMenu />

      {/* Breadcrumb */}
      <div className="hidden lg:block">
        <Breadcrumb />
      </div>

      {/* Spacer */}
      <div className="flex-1" />

      {/* Theme Toggle */}
      <ThemeToggle />

      {/* No computador, o sino e o usuário ficam no rodapé do menu lateral. */}
      <div className="flex items-center gap-2 lg:hidden">
        <NotificationBell />
        <UserMenu />
      </div>
    </header>
  );
}
