import { Users } from "lucide-react";
import { t } from "@/i18n";
import { cn } from "@/lib/utils";
import { PresenceDot } from "@/features/communication/omnichannel/components/PresenceDot";
import { formatConversationTimestamp } from "@/features/communication/omnichannel/utils/messageDates";
import type { TeamChat } from "../types/teamChat.types";

type Props = {
  chats: TeamChat[];
  userId: string;
  activeId: string | null;
  onSelect: (id: string) => void;
};

export function TeamChatList({ chats, userId, activeId, onSelect }: Props) {
  return (
    <ul className="divide-y">
      {chats.map((chat) => {
        const other = chat.members.find((m) => m.id !== userId);
        return (
          <li key={chat.id}>
            <button
              type="button"
              aria-current={chat.id === activeId}
              onClick={() => onSelect(chat.id)}
              className={cn(
                "flex w-full items-center gap-3 px-3 py-3 text-left hover:bg-muted/60",
                chat.id === activeId && "bg-muted",
              )}
            >
              {chat.kind === "GROUP" ? (
                <Users className="h-4 w-4 shrink-0 text-muted-foreground" aria-hidden />
              ) : (
                <span className="flex w-4 shrink-0 justify-center">
                  <PresenceDot presence={other?.presence ?? "OFFLINE"} />
                </span>
              )}
              <span className="min-w-0 flex-1">
                <span className="flex items-baseline justify-between gap-2">
                  <span className={cn("truncate text-sm", chat.unread > 0 && "font-semibold")}>
                    {chat.name}
                  </span>
                  {chat.lastMessageAt && (
                    <span className="shrink-0 text-xs text-muted-foreground">
                      {formatConversationTimestamp(chat.lastMessageAt)}
                    </span>
                  )}
                </span>
                <span className="block truncate text-xs text-muted-foreground">
                  {chat.lastMessage
                    ? chat.kind === "GROUP"
                      ? `${chat.lastAuthorName}: ${chat.lastMessage}`
                      : chat.lastMessage
                    : t("team.noMessages")}
                </span>
              </span>
              {chat.unread > 0 && (
                <span
                  className="rounded-full bg-primary px-1.5 text-xs font-medium tabular-nums text-primary-foreground"
                  aria-label={t("team.unreadCount", { n: chat.unread })}
                >
                  {chat.unread > 99 ? "99+" : chat.unread}
                </span>
              )}
            </button>
          </li>
        );
      })}
    </ul>
  );
}
