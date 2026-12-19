"use client";

import { useRouter } from "next/navigation";
import type { LucideIcon } from "lucide-react";
import { t } from "@/i18n";
import { Dialog, DialogContent, DialogTitle } from "@/components/ui/dialog";
import {
  Command,
  CommandEmpty,
  CommandInput,
  CommandItem,
  CommandList,
} from "@/components/ui/command";
import { APP_PAGES, NAVIGATION } from "./navigation";
import { useSettingsSections } from "./useSettingsSections";
import { useVisibleNavItems } from "./useVisibleNavItems";

type Page = { label: string; group: string; href: string; icon: LucideIcon };

/** Sem acento e sem diferença de maiúsculas: "historico" acha "Histórico". */
const normalize = (text: string) => text.normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase();

const matches = (_value: string, search: string, keywords: string[] = []) =>
  normalize(keywords.join(" ")).includes(normalize(search.trim())) ? 1 : 0;

/** Páginas que a pessoa pode abrir, sem repetir as que estão em dois grupos. */
function useAllowedPages(): Page[] {
  const visibleItems = useVisibleNavItems();
  const sections = useSettingsSections();

  const pages: Page[] = [
    ...NAVIGATION.flatMap((group) =>
      visibleItems(group.items).flatMap((item) => [
        { label: item.label, group: group.title ?? "", href: item.href, icon: item.icon },
        ...(item.children ?? []).map((child) => ({
          label: child.label,
          group: item.label,
          href: child.href,
          icon: item.icon,
        })),
      ]),
    ),
    ...visibleItems(APP_PAGES).map((item) => ({
      label: item.label,
      group: "Conexões",
      href: item.href,
      icon: item.icon,
    })),
    ...sections.flatMap((section) =>
      section.tabs.map((tab) => ({
        label: tab.label,
        group: `Configurações · ${section.label}`,
        href: tab.href,
        icon: section.icon,
      })),
    ),
  ];
  return pages.filter((page, i) => pages.findIndex((p) => p.href === page.href) === i);
}

type GoToDialogProps = { open: boolean; onOpenChange: (open: boolean) => void };

/** Busca "Ir para" (Ctrl K). */
export function GoToDialog({ open, onOpenChange }: GoToDialogProps) {
  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="overflow-hidden p-0" aria-describedby={undefined}>
        <DialogTitle className="sr-only">{t("nav.goTo")}</DialogTitle>
        <GoToList onClose={() => onOpenChange(false)} />
      </DialogContent>
    </Dialog>
  );
}

function GoToList({ onClose }: { onClose: () => void }) {
  const router = useRouter();
  const pages = useAllowedPages();

  return (
    <Command filter={matches}>
      <CommandInput placeholder={t("nav.goTo.placeholder")} className="h-12" />
      <CommandList className="p-2">
        <CommandEmpty>{t("nav.goTo.empty")}</CommandEmpty>
        {pages.map((page) => (
          <CommandItem
            key={page.href}
            value={page.href}
            keywords={[page.label, page.group]}
            onSelect={() => {
              onClose();
              router.push(page.href);
            }}
          >
            <page.icon />
            <span className="flex-1">{page.label}</span>
            <span className="text-xs text-muted-foreground">{page.group}</span>
          </CommandItem>
        ))}
      </CommandList>
    </Command>
  );
}
