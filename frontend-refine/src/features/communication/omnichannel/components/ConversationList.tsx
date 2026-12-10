"use client";

import { CheckCheck, Loader2 } from "lucide-react";
import { ScrollArea } from "@/components/ui/scroll-area";
import { EmptyState } from "@/components/common/EmptyState";
import { useNow } from "../hooks/useOmnichannel";
import type { ChannelType, Conversation } from "../types/omnichannel.types";
import { ConversationItem } from "./inbox/ConversationItem";

type Props = {
  conversations: Conversation[];
  isLoading: boolean;
  activeId: string | null;
  onSelect: (conversation: Conversation) => void;
  /** Sem ele, a opção de ignorar não aparece (usuário sem permissão). */
  onIgnore?: (conversation: Conversation) => void;
  /** Texto do estado vazio (muda por aba e busca). */
  emptyTitle?: string;
  emptyDescription?: string;
  /** Sem ele, o botão Aceitar não aparece nos itens sem dono. */
  onAccept?: (conversation: Conversation) => void;
  /** Tipo do canal listado (ícone no rodapé do item). */
  channelType?: ChannelType;
};

export function ConversationList({
  conversations,
  isLoading,
  activeId,
  onSelect,
  onIgnore,
  emptyTitle = "Tudo limpo por aqui",
  emptyDescription = "Quando um cliente enviar mensagem, a conversa aparecerá aqui.",
  channelType,
  onAccept,
}: Props) {
  const now = useNow();

  if (isLoading) {
    return (
      <div className="flex items-center justify-center gap-2 py-16 text-muted-foreground">
        <Loader2 className="h-4 w-4 animate-spin" /> Carregando…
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
    <ScrollArea className="h-full" type="always">
      <div className="divide-y">
        {conversations.map((c) => (
          <ConversationItem
            key={c.id}
            conversation={c}
            active={activeId === c.id}
            now={now}
            channelType={channelType}
            onSelect={onSelect}
            onIgnore={onIgnore}
            onAccept={onAccept}
          />
        ))}
      </div>
    </ScrollArea>
  );
}
