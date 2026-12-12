"use client";

import { t } from "@/i18n";
import { CheckCheck, Loader2 } from "lucide-react";
import { Checkbox } from "@/components/ui/checkbox";
import { EmptyState } from "@/components/common/EmptyState";
import { useNow } from "../hooks/useOmnichannel";
import type { ChannelType, Conversation } from "../types/omnichannel.types";
import { conversationTitle } from "../utils/inbox";
import { ConversationItem } from "./inbox/ConversationItem";

type Props = {
  conversations: Conversation[];
  isLoading: boolean;
  activeId: string | null;
  onSelect: (conversation: Conversation) => void;
  /** Sem ele, a opção de ignorar não aparece (usuário sem permissão). */
  onIgnore?: (conversation: Conversation) => void;
  onTogglePin?: (conversation: Conversation) => void;
  /** Texto do estado vazio (muda por aba e busca). */
  emptyTitle?: string;
  emptyDescription?: string;
  /** Sem ele, o botão Aceitar não aparece nos itens sem dono. */
  onAccept?: (conversation: Conversation) => void;
  /** Tipo do canal listado (ícone no rodapé do item). */
  channelType?: ChannelType;
  /** Modo seleção: ids marcados e como marcar/desmarcar. */
  selection?: { ids: string[]; onToggle: (id: string) => void };
};

export function ConversationList({
  conversations,
  isLoading,
  activeId,
  onSelect,
  onIgnore,
  onTogglePin,
  emptyTitle = t("inbox.empty.title"),
  emptyDescription = t("inbox.empty.text"),
  channelType,
  onAccept,
  selection,
}: Props) {
  const now = useNow();

  if (isLoading) {
    return (
      <div className="flex items-center justify-center gap-2 py-16 text-muted-foreground">
        <Loader2 className="h-4 w-4 animate-spin" /> {t("common.loading")}
      </div>
    );
  }

  if (conversations.length === 0) {
    return (
      <EmptyState
        icon={<CheckCheck className="h-8 w-8 text-muted-foreground" />}
        title={emptyTitle}
        description={emptyDescription}
      />
    );
  }

  return (
    // Rolagem nativa: o ScrollArea do Radix alarga o item e esconde o horário e os não lidos.
    <div className="h-full overflow-y-auto overscroll-contain">
      <div className="divide-y">
        {conversations.map((c) => (
          <div key={c.id} className="flex items-center">
            {selection && (
              <Checkbox
                className="ml-3 shrink-0"
                aria-label={t("bulk.select", { name: conversationTitle(c) })}
                checked={selection.ids.includes(c.id)}
                onCheckedChange={() => selection.onToggle(c.id)}
              />
            )}
            <div className="min-w-0 flex-1">
              <ConversationItem
                conversation={c}
                active={activeId === c.id}
                now={now}
                channelType={channelType}
                onSelect={selection ? () => selection.onToggle(c.id) : onSelect}
                onIgnore={selection ? undefined : onIgnore}
                onTogglePin={selection ? undefined : onTogglePin}
                onAccept={selection ? undefined : onAccept}
              />
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
