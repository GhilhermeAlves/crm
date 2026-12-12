import { ROUTES } from "@/lib/constants";
import { t } from "@/i18n";
import type { NavItem } from "./navigation";

/** "warning" = alguém precisa agir (ponto laranja); "info" = novidade (ponto cinza). */
export type MenuBadgeTone = "warning" | "info";

export type MenuBadge = {
  count: number;
  tone: MenuBadgeTone;
  /** Explicação do número, para o title e o leitor de tela. */
  label: string;
  /** Repete conversas contadas em outro item: acende o ponto do grupo, mas não soma. */
  excludeFromTotal?: boolean;
};

/** Contador de cada página, pelo href. Página sem nada pendente não aparece. */
export type MenuBadges = Record<string, MenuBadge | undefined>;

export type MenuBadgeSources = {
  inbox?: { pending: number; mine: number };
  teamUnread?: number;
  tasks?: { overdue: number; today: number };
  liveWaiting?: number;
};

export function buildMenuBadges({
  inbox,
  teamUnread = 0,
  tasks,
  liveWaiting = 0,
}: MenuBadgeSources): MenuBadges {
  const badges: MenuBadges = {};
  if (inbox && inbox.pending + inbox.mine > 0) {
    badges[ROUTES.INBOX] = {
      count: inbox.pending + inbox.mine,
      tone: inbox.pending > 0 ? "warning" : "info",
      label: t("nav.badge.inbox", inbox),
    };
  }
  if (teamUnread > 0) {
    badges[ROUTES.TEAM_CHAT] = {
      count: teamUnread,
      tone: "info",
      label: t("nav.badge.team", { n: teamUnread }),
    };
  }
  if (tasks && tasks.overdue + tasks.today > 0) {
    badges[ROUTES.TASKS] = {
      count: tasks.overdue + tasks.today,
      tone: tasks.overdue > 0 ? "warning" : "info",
      label: t("nav.badge.tasks", tasks),
    };
  }
  if (liveWaiting > 0) {
    badges[ROUTES.LIVE] = {
      count: liveWaiting,
      tone: "warning",
      label: t("nav.badge.live", { n: liveWaiting }),
      excludeFromTotal: true,
    };
  }
  return badges;
}

/** Soma dos itens visíveis do grupo; laranja se algum deles pede ação. */
export function groupBadge(items: NavItem[], badges: MenuBadges): MenuBadge | undefined {
  const own = items.flatMap((item) => {
    const badge = badges[item.href];
    return badge ? [{ ...badge, item: item.label }] : [];
  });
  if (own.length === 0) return undefined;
  return {
    count: own.reduce((sum, b) => sum + (b.excludeFromTotal ? 0 : b.count), 0),
    tone: own.some((b) => b.tone === "warning") ? "warning" : "info",
    label: own.map((b) => `${b.item}: ${b.label}`).join(" · "),
  };
}
