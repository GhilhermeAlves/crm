"use client";

import { create } from "zustand";
import { createJSONStorage, persist } from "zustand/middleware";

/**
 * Estado de UI do menu lateral (padrão `stores/` do Portal Praia).
 * Só `collapsed` é persistido; `mobileOpen` e `openGroup` são efêmeros.
 * `skipHydration`: o servidor renderiza com o valor padrão e o cliente
 * reidrata depois de montar (`rehydrateSidebarStore`), sem hydration mismatch.
 */
type SidebarState = {
  collapsed: boolean;
  mobileOpen: boolean;
  /** Título do grupo aberto: um por vez. */
  openGroup: string | null;
  toggle: () => void;
  setMobileOpen: (open: boolean) => void;
  setOpenGroup: (title: string | null) => void;
};

export const useSidebarStore = create<SidebarState>()(
  persist(
    (set) => ({
      collapsed: false,
      mobileOpen: false,
      openGroup: null,
      toggle: () => set((s) => ({ collapsed: !s.collapsed })),
      setMobileOpen: (open) => set({ mobileOpen: open }),
      setOpenGroup: (title) => set({ openGroup: title }),
    }),
    {
      name: "sidebar-ui",
      storage: createJSONStorage(() => localStorage),
      partialize: (s) => ({ collapsed: s.collapsed }),
      skipHydration: true,
    },
  ),
);

export const useSidebar = useSidebarStore;

/** Chave usada antes da store (valor JSON puro: `true`/`false`). */
const LEGACY_KEY = "sidebar-collapsed";

export function rehydrateSidebarStore() {
  try {
    const legacy = window.localStorage.getItem(LEGACY_KEY);
    if (legacy !== null) {
      useSidebarStore.setState({ collapsed: JSON.parse(legacy) === true });
      window.localStorage.removeItem(LEGACY_KEY);
    }
  } catch {
    // localStorage indisponível: segue com o padrão
  }
  void useSidebarStore.persist.rehydrate();
}
