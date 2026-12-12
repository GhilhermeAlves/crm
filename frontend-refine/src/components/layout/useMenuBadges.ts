"use client";

import { useMemo } from "react";
import { useQuery } from "@tanstack/react-query";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useActiveCompanyModules } from "@/features/identity/modules/hooks/useCompanyModules";
import type { CompanyModuleName } from "@/features/identity/modules/types/modules.types";
import { OmnichannelService } from "@/features/communication/omnichannel/services/omnichannel.service";
import { TeamChatService } from "@/features/communication/teamchat/services/teamChat.service";
import { TaskService } from "@/features/sales/tasks/services/task.service";
import { buildMenuBadges, type MenuBadges } from "./menuBadges";

/** O menu está em todas as páginas: consulta com folga, só com a aba visível. */
const REFRESH_MS = 30_000;

/**
 * Contadores do menu lateral. As chaves começam como as das próprias telas, então
 * atender, ler ou concluir algo nelas também atualiza o menu.
 */
export function useMenuBadges(): MenuBadges {
  const { user } = useAuth();
  const { can } = useAuthorization();
  const { enabledModules } = useActiveCompanyModules();
  const companyId = user?.companyId ?? null;
  // Só consulta com os módulos já carregados: módulo desligado responde 403.
  const allowed = (permission: string, module: CompanyModuleName) =>
    !!companyId && can(permission) && !!enabledModules?.includes(module);
  const options = { refetchInterval: REFRESH_MS, retry: false } as const;

  const inbox = useQuery({
    queryKey: ["omnichannel", "conversations", "menu", companyId],
    queryFn: () => OmnichannelService.listConversations({}, 0, 1),
    enabled: allowed("omnichannel:read", "INBOX"),
    ...options,
  });
  const team = useQuery({
    queryKey: ["team-chats", "list"],
    queryFn: () => TeamChatService.list(),
    enabled: allowed("team-chat:use", "INBOX"),
    ...options,
  });
  const tasks = useQuery({
    queryKey: ["tasks", companyId, "board", "menu"],
    queryFn: () => TaskService.board(companyId as string, "OVERDUE", { mine: true }, 1),
    enabled: allowed("task:read", "TASKS"),
    ...options,
  });
  const live = useQuery({
    queryKey: ["omnichannel", "monitor", "summary"],
    queryFn: () => OmnichannelService.monitorSummary(),
    enabled: allowed("omnichannel:monitor", "INBOX"),
    ...options,
  });

  return useMemo(
    () =>
      buildMenuBadges({
        inbox: inbox.data && {
          pending: inbox.data.counts?.PENDING ?? 0,
          mine: inbox.data.counts?.MINE ?? 0,
        },
        teamUnread: team.data?.reduce((sum, chat) => sum + chat.unread, 0),
        tasks: tasks.data && {
          overdue: tasks.data.counts.overdue,
          today: tasks.data.counts.today,
        },
        liveWaiting: live.data && live.data.waiting + live.data.customerWaiting,
      }),
    [inbox.data, team.data, tasks.data, live.data],
  );
}
