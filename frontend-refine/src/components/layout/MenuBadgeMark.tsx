import { cn } from "@/lib/utils";
import { t } from "@/i18n";
import type { MenuBadge } from "./menuBadges";

const DOT_COLOR = { warning: "bg-amber-500", info: "bg-slate-400" } as const;

/** Ponto e número à direita do item do menu. */
export function MenuBadgeMark({ badge }: { badge?: MenuBadge }) {
  if (!badge) return null;
  return (
    <span
      title={badge.label}
      className="flex shrink-0 items-center gap-1.5 text-xs font-medium tabular-nums opacity-90"
    >
      {badge.tone === "warning" && (
        <>
          <span aria-hidden="true" className={cn("h-1.5 w-1.5 rounded-full", DOT_COLOR.warning)} />
          <span className="sr-only">{t("nav.pending")}</span>
        </>
      )}
      {badge.count > 0 && <span>{badge.count > 99 ? "99+" : badge.count}</span>}
    </span>
  );
}

/** Ponto no canto do ícone, com a barra recolhida. O pai precisa ser `relative`. */
export function MenuBadgeDot({ badge }: { badge?: MenuBadge }) {
  if (!badge) return null;
  return (
    <span
      aria-hidden="true"
      data-testid="menu-dot"
      data-tone={badge.tone}
      className={cn(
        "absolute -right-1.5 -top-1.5 h-2 w-2 rounded-full ring-2 ring-slate-900",
        DOT_COLOR[badge.tone],
      )}
    />
  );
}
