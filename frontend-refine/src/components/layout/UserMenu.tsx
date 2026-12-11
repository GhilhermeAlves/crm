"use client";

import { LogOut, User } from "lucide-react";
import Link from "next/link";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { ProfileAvatar } from "./ProfileAvatar";
import { CompanySwitcher } from "./CompanySwitcher";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { Button } from "@/components/ui/button";
import { ROUTES } from "@/lib/constants";
import { cn } from "@/lib/utils";

type UserMenuProps = {
  /** "sidebar": no rodapé do menu lateral. */
  placement?: "header" | "sidebar";
  collapsed?: boolean;
};

export function UserMenu({ placement = "header", collapsed = false }: UserMenuProps) {
  const { user, logout } = useAuth();
  const inSidebar = placement === "sidebar";

  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        {inSidebar ? (
          <Button
            variant="ghost"
            aria-label={collapsed ? user?.name : undefined}
            className={cn(
              "h-11 min-w-0 gap-2 text-white hover:bg-purple-500/20 hover:text-white",
              collapsed ? "w-full px-0" : "flex-1 justify-start px-2",
            )}
          >
            <ProfileAvatar />
            {!collapsed && <span className="truncate text-sm font-medium">{user?.name}</span>}
          </Button>
        ) : (
          <Button variant="ghost" className="relative h-10 gap-2 px-2">
            <ProfileAvatar />
            <span className="hidden text-sm font-medium md:inline-block">{user?.name}</span>
          </Button>
        )}
      </DropdownMenuTrigger>
      <DropdownMenuContent
        className="w-56"
        side={inSidebar ? "right" : "bottom"}
        align="end"
        collisionPadding={8}
      >
        <DropdownMenuLabel className="font-normal">
          <div className="flex flex-col space-y-1">
            <p className="text-sm font-medium leading-none">{user?.name}</p>
            <p className="text-xs leading-none text-muted-foreground">{user?.email}</p>
          </div>
        </DropdownMenuLabel>
        <CompanySwitcher />
        <DropdownMenuSeparator />
        <DropdownMenuItem asChild>
          <Link href={ROUTES.PROFILE}>
            <User className="mr-2 h-4 w-4" />
            Perfil
          </Link>
        </DropdownMenuItem>
        <DropdownMenuSeparator />
        <DropdownMenuItem onClick={logout}>
          <LogOut className="mr-2 h-4 w-4" />
          Sair
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}
