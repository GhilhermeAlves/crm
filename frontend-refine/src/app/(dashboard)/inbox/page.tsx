"use client";

import { useMemo, useState } from "react";
import { cn } from "@/lib/utils";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { ConversationList } from "@/features/communication/omnichannel/components/ConversationList";
import { ChatThread } from "@/features/communication/omnichannel/components/ChatThread";
import { InboxHeader } from "@/features/communication/omnichannel/components/inbox/InboxHeader";
import { InboxSearchBar } from "@/features/communication/omnichannel/components/inbox/InboxSearchBar";
import { InboxTabs } from "@/features/communication/omnichannel/components/inbox/InboxTabs";
import {
  useAddIgnoredContact,
  useChannels,
  useConversation,
  useConversations,
  useIgnoredContacts,
  useMarkRead,
  useOmnichannelPermissions,
  useSendMessage,
} from "@/features/communication/omnichannel/hooks/useOmnichannel";
import {
  INBOX_TAB_LABELS,
  type ChannelType,
  type Conversation,
  type ConversationQueueState,
} from "@/features/communication/omnichannel/types/omnichannel.types";
import {
  countByTab,
  isInTab,
  matchesSearch,
  sortConversations,
  type InboxSort,
} from "@/features/communication/omnichannel/utils/inbox";

const CHANNEL_LABEL: Record<ChannelType, string> = { WHATSAPP: "WhatsApp", INSTAGRAM: "Instagram" };
const CHANNEL_TYPES: ChannelType[] = ["WHATSAPP", "INSTAGRAM"];

const EMPTY_TEXT: Record<ConversationQueueState, string> = {
  MINE: "Nenhuma conversa em atendimento humano.",
  PENDING: "Nenhuma conversa aguardando resposta.",
  AI: "Nenhuma conversa sendo atendida pela IA.",
  SNOOZED: "O adiamento de conversas chega em breve.",
  RESOLVED: "Nenhuma conversa resolvida.",
};

const digits = (phone: string) => phone.replace(/\D/g, "");

export default function InboxPage() {
  const { data: page } = useConversations();
  const [selected, setSelected] = useState<Conversation | null>(null);
  const [toIgnore, setToIgnore] = useState<Conversation | null>(null);
  const [channelFilter, setChannelFilter] = useState<ChannelType>("WHATSAPP");
  const [tab, setTab] = useState<ConversationQueueState>("MINE");
  const [query, setQuery] = useState("");
  const [sort, setSort] = useState<InboxSort>("RECENT");
  const { data: channels = [] } = useChannels();

  const conversation = useConversation(selected?.id ?? null);
  const sendMessage = useSendMessage();
  const markRead = useMarkRead();
  const { canSend, canUpdate } = useOmnichannelPermissions();
  const { data: ignored = [] } = useIgnoredContacts();
  const addIgnored = useAddIgnoredContact();

  // Contatos ignorados saem da lista; voltam ao remover em Canais → Contatos ignorados.
  const conversations = useMemo(() => {
    const ignoredPhones = new Set(ignored.map((c) => digits(c.phone)));
    const typeByChannel = new Map(channels.map((ch) => [ch.id, ch.type]));
    return (page?.content ?? []).filter(
      (c) =>
        !ignoredPhones.has(digits(c.externalPhone)) &&
        typeByChannel.get(c.channelId) === channelFilter,
    );
  }, [page, ignored, channels, channelFilter]);

  const counts = useMemo(() => countByTab(conversations), [conversations]);

  const visible = useMemo(
    () =>
      sortConversations(
        conversations.filter((c) => isInTab(c, tab) && matchesSearch(c, query)),
        sort,
      ),
    [conversations, tab, query, sort],
  );

  const channelName = selected
    ? (channels.find((ch) => ch.id === selected.channelId)?.name ?? null)
    : null;

  const handleSelect = (c: Conversation) => {
    setSelected(c);
    if (c.unreadCount > 0) {
      markRead.mutate(c.id);
    }
  };

  const handleConfirmIgnore = () => {
    if (!toIgnore) return;
    addIgnored.mutate(
      { phone: toIgnore.externalPhone },
      {
        onSuccess: () => {
          if (selected?.id === toIgnore.id) setSelected(null);
          setToIgnore(null);
        },
      },
    );
  };

  const channelSwitch = (
    <div className="inline-flex rounded-md border p-0.5" role="group" aria-label="Canal">
      {CHANNEL_TYPES.map((type) => (
        <button
          key={type}
          type="button"
          aria-pressed={channelFilter === type}
          className={cn(
            "rounded px-2 py-0.5 text-xs font-medium transition-colors",
            channelFilter === type
              ? "bg-primary text-primary-foreground"
              : "text-muted-foreground hover:text-foreground",
          )}
          onClick={() => {
            if (type === channelFilter) return;
            setChannelFilter(type);
            setSelected(null);
          }}
        >
          {CHANNEL_LABEL[type]}
        </button>
      ))}
    </div>
  );

  return (
    <>
      <Card className="h-[calc(100dvh-140px)] min-h-[480px] overflow-hidden">
        <div className="grid h-full grid-cols-1 md:grid-cols-[340px_1fr]">
          <div
            className={cn(
              "min-h-0 flex-col overflow-hidden md:flex md:border-r",
              selected ? "hidden" : "flex",
            )}
          >
            <InboxHeader
              mine={counts.MINE}
              queue={counts.PENDING}
              withAi={counts.AI}
              actions={channelSwitch}
            />
            <InboxSearchBar
              query={query}
              onQueryChange={setQuery}
              sort={sort}
              onSortChange={setSort}
            />
            <InboxTabs value={tab} counts={counts} onChange={setTab} />
            <div className="min-h-0 flex-1">
              <ConversationList
                conversations={visible}
                isLoading={!page}
                activeId={selected?.id ?? null}
                onSelect={handleSelect}
                onIgnore={canUpdate ? setToIgnore : undefined}
                emptyTitle={query ? "Nenhuma conversa encontrada" : "Tudo limpo por aqui"}
                emptyDescription={
                  query ? `Nada em ${INBOX_TAB_LABELS[tab]} para "${query}".` : EMPTY_TEXT[tab]
                }
              />
            </div>
          </div>
          <div
            className={cn("min-h-0 flex-col overflow-hidden md:flex", selected ? "flex" : "hidden")}
          >
            <ChatThread
              detail={conversation.data}
              isLoading={conversation.isLoading}
              canSend={canSend}
              sending={sendMessage.isPending}
              channelName={channelName}
              onBack={() => setSelected(null)}
              onIgnore={canUpdate && selected ? () => setToIgnore(selected) : undefined}
              onSend={(body) => {
                if (selected) sendMessage.mutate({ conversationId: selected.id, body });
              }}
            />
          </div>
        </div>
      </Card>

      <ConfirmDialog
        open={toIgnore !== null}
        onOpenChange={(open) => !open && setToIgnore(null)}
        title="Ignorar contato?"
        description={`A IA deixa de responder ${toIgnore?.externalPhone ?? ""} e as novas mensagens dele não serão gravadas. A conversa sai do Inbox. Para desfazer, remova o número em Canais → Contatos ignorados.`}
        confirmLabel="Ignorar"
        variant="destructive"
        onConfirm={handleConfirmIgnore}
        isLoading={addIgnored.isPending}
      />
    </>
  );
}
