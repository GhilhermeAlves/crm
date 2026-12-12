import { describe, expect, it } from "vitest";
import { Activity, MessageSquare } from "lucide-react";
import { buildMenuBadges, groupBadge } from "@/components/layout/menuBadges";

const items = [
  { label: "Conversas", href: "/inbox", icon: MessageSquare },
  { label: "Painel ao vivo", href: "/live", icon: Activity },
];

describe("contadores do menu", () => {
  it("sem nada pendente não cria contador", () => {
    const badges = buildMenuBadges({
      inbox: { pending: 0, mine: 0 },
      tasks: { overdue: 0, today: 0 },
    });
    expect(badges).toEqual({});
    expect(groupBadge(items, badges)).toBeUndefined();
  });

  it("fila e atraso pedem atenção; o resto é só aviso", () => {
    const urgent = buildMenuBadges({
      inbox: { pending: 2, mine: 1 },
      tasks: { overdue: 1, today: 4 },
    });
    expect(urgent["/inbox"]).toMatchObject({ count: 3, tone: "warning" });
    expect(urgent["/tasks"]).toMatchObject({ count: 5, tone: "warning" });

    const calm = buildMenuBadges({
      inbox: { pending: 0, mine: 1 },
      teamUnread: 2,
      tasks: { overdue: 0, today: 4 },
    });
    expect(calm["/inbox"]?.tone).toBe("info");
    expect(calm["/team-chat"]).toMatchObject({ count: 2, tone: "info" });
    expect(calm["/tasks"]?.tone).toBe("info");
  });

  it("o painel ao vivo acende o ponto do grupo sem somar de novo", () => {
    const badges = buildMenuBadges({ inbox: { pending: 0, mine: 1 }, liveWaiting: 3 });
    expect(groupBadge(items, badges)).toMatchObject({ count: 1, tone: "warning" });
  });
});
