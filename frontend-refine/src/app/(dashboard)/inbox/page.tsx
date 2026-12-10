"use client";

import { useState } from "react";
import { cn } from "@/lib/utils";
import { Sheet, SheetContent, SheetTitle } from "@/components/ui/sheet";
import { useLocalStorage } from "@/hooks/useLocalStorage";
import { ContactPanel } from "@/features/communication/omnichannel/components/contact/ContactPanel";
import { useDebouncedValue } from "@/hooks/useDebouncedValue";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { ConversationList } from "@/features/communication/omnichannel/components/ConversationList";
import { ChatThread } from "@/features/communication/omnichannel/components/ChatThread";
import { InboxHeader } from "@/features/communication/omnichannel/components/inbox/InboxHeader";
import { InboxSearchBar } from "@/features/communication/omnichannel/components/inbox/InboxSearchBar";
import { InboxTabs } from "@/features/communication/omnichannel/components/inbox/InboxTabs";
import {
  MESSAGES_PAGE_SIZE,
  useAddIgnoredContact,
  useChannels,
  useConversation,
  useAcceptConversation,
  useConversations,
  useMarkRead,
  useQueues,
  useOmnichannelPermissions,
  useSendMessage,
} from "@/features/communication/omnichannel/hooks/useOmnichannel";
import {
  INBOX_TAB_LABELS,
  type ChannelType,
  type Conversation,
  type ConversationQueueState,
  type InboxSort,
} from "@/features/communication/omnichannel/types/omnichannel.types";
import { INBOX_TABS, normalizeCounts } from "@/features/communication/omnichannel/utils/inbox";

const CHANNEL_LABEL: Record<ChannelType, string> = { WHATSAPP: "WhatsApp", INSTAGRAM: "Instagram" };
const CHANNEL_TYPES: ChannelType[] = ["WHATSAPP", "INSTAGRAM"];

const EMPTY_TEXT: Record<ConversationQueueState, string> = {
  MINE: "Nenhuma conversa com você. Aceite uma em Pendentes.",
  PENDING: "Nenhuma conversa aguardando atendimento.",
  AI: "Nenhuma conversa sendo atendida pela IA.",
  SNOOZED: "Nenhuma conversa adiada.",
  RESOLVED: "Nenhuma conversa resolvida.",
  ALL: "Nenhuma conversa.",
};

export default function InboxPage() {
  const [selected, setSelected] = useState<Conversation | null>(null);
  const [toIgnore, setToIgnore] = useState<Conversation | null>(null);
  const [channelFilter, setChannelFilter] = useState<ChannelType>("WHATSAPP");
  const [tab, setTab] = useState<ConversationQueueState>("MINE");
  const [query, setQuery] = useState("");
  const [sort, setSort] = useState<InboxSort>("RECENT");
  const [queueId, setQueueId] = useState("");
  const q = useDebouncedValue(query, 300);
  // Abas, busca, ordenação e contatos ignorados são aplicados no servidor.
  const { data: page } = useConversations({
    tab,
    q,
    channelType: channelFilter,
    sort,
    ...(queueId ? { queueId } : {}),
  });
  const { data: queues = [] } = useQueues();
  const { data: channels = [] } = useChannels();

  const [messageCount, setMessageCount] = useState(MESSAGES_PAGE_SIZE);
  const conversation = useConversation(selected?.id ?? null, messageCount);
  // Em tela larga o painel é uma coluna (a escolha fica salva); nas menores, abre por cima.
  const [panelOpen, setPanelOpen] = useLocalStorage("inbox:contact-panel", true);
  const [sheetOpen, setSheetOpen] = useState(false);
  const showPanel = panelOpen && !!conversation.data;
  const toggleContact = () => {
    if (window.matchMedia("(min-width: 1280px)").matches) setPanelOpen(!panelOpen);
    else setSheetOpen(true);
  };

  const sendMessage = useSendMessage();
  const markRead = useMarkRead();
  const { canSend, canUpdate, canTakeover, canSeeAll } = useOmnichannelPermissions();
  const tabs = canSeeAll ? [...INBOX_TABS, "ALL" as const] : INBOX_TABS;
  const accept = useAcceptConversation();
  const addIgnored = useAddIgnoredContact();

  const conversations = page?.content ?? [];
  const counts = normalizeCounts(page?.counts);

  const channelName = selected
    ? (channels.find((ch) => ch.id === selected.channelId)?.name ?? null)
    : null;

  const handleSelect = (c: Conversation) => {
    if (c.id !== selected?.id) setMessageCount(MESSAGES_PAGE_SIZE);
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
        <div
          className={cn(
            "grid h-full grid-cols-1 md:grid-cols-[340px_minmax(0,1fr)]",
            showPanel && "xl:grid-cols-[340px_minmax(0,1fr)_300px]",
          )}
        >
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
              queues={queues}
              queueId={queueId}
              onQueueChange={setQueueId}
            />
            <InboxTabs value={tab} counts={counts} onChange={setTab} tabs={tabs} />
            <div className="min-h-0 flex-1">
              <ConversationList
                conversations={conversations}
                channelType={channelFilter}
                onAccept={
                  canSend || canTakeover
                    ? (c) => {
                        handleSelect(c);
                        accept.mutate(c.id);
                      }
                    : undefined
                }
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
              onNeedMessages={(count) =>
                // Em múltiplos da página, para não refazer a busca a cada resultado.
                setMessageCount((n) =>
                  Math.max(n, Math.ceil(count / MESSAGES_PAGE_SIZE) * MESSAGES_PAGE_SIZE),
                )
              }
              onToggleContact={toggleContact}
              onBack={() => setSelected(null)}
              onIgnore={canUpdate && selected ? () => setToIgnore(selected) : undefined}
              onSend={(body) => {
                if (selected) sendMessage.mutate({ conversationId: selected.id, body });
              }}
            />
          </div>
          {showPanel && conversation.data && (
            <div className="hidden min-h-0 border-l xl:block">
              <ContactPanel conversation={conversation.data} onClose={() => setPanelOpen(false)} />
            </div>
          )}
        </div>
      </Card>

      <Sheet open={sheetOpen && !!conversation.data} onOpenChange={setSheetOpen}>
        <SheetContent side="right" className="p-0" aria-describedby={undefined}>
          <SheetTitle className="sr-only">Dados do contato</SheetTitle>
          {conversation.data && <ContactPanel conversation={conversation.data} />}
        </SheetContent>
      </Sheet>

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
