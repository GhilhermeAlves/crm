"use client";

import { t } from "@/i18n";
import { useEffect, useState } from "react";
import { ListChecks, MessageSquareText, MessageSquarePlus } from "lucide-react";
import { StartConversationDialog } from "@/features/communication/omnichannel/components/inbox/StartConversationDialog";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";
import { Sheet, SheetContent, SheetTitle } from "@/components/ui/sheet";
import { useLocalStorage } from "@/hooks/useLocalStorage";
import { SidePanel } from "@/features/communication/omnichannel/components/contact/SidePanel";
import { useDebouncedValue } from "@/hooks/useDebouncedValue";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { ConversationList } from "@/features/communication/omnichannel/components/ConversationList";
import { ChatThread } from "@/features/communication/omnichannel/components/ChatThread";
import { BulkSelectBar } from "@/features/communication/omnichannel/components/inbox/BulkSelectBar";
import { InboxFilters } from "@/features/communication/omnichannel/components/inbox/InboxFilters";
import { MessageSearch } from "@/features/communication/omnichannel/components/inbox/MessageSearch";
import { useInboxRealtime } from "@/features/communication/omnichannel/hooks/useInboxRealtime";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useContactTags } from "@/features/masterdata/contacts/hooks/useContacts";
import { InboxHeader } from "@/features/communication/omnichannel/components/inbox/InboxHeader";
import { PauseButton } from "@/features/communication/omnichannel/components/inbox/PauseButton";
import { InboxSearchBar } from "@/features/communication/omnichannel/components/inbox/InboxSearchBar";
import { InboxTabs } from "@/features/communication/omnichannel/components/inbox/InboxTabs";
import {
  MESSAGES_PAGE_SIZE,
  useAddIgnoredContact,
  useBulkAction,
  useInboxAgents,
  useChannels,
  usePinConversation,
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
  type Channel,
  type ChannelType,
  type Conversation,
  type ConversationQueueState,
  type InboxExtraFilters,
  type InboxMessageHit,
  type InboxSort,
} from "@/features/communication/omnichannel/types/omnichannel.types";
import { INBOX_TABS, normalizeCounts } from "@/features/communication/omnichannel/utils/inbox";

const CHANNEL_LABEL: Record<ChannelType, string> = {
  WHATSAPP: "WhatsApp",
  INSTAGRAM: "Instagram",
  EMAIL: "E-mail",
};
const CHANNEL_TYPES: ChannelType[] = ["WHATSAPP", "INSTAGRAM"];

/** Painel da tela: cantos arredondados e rolagem própria. */
const PANE = "min-h-0 min-w-0 flex-col overflow-hidden rounded-2xl border bg-card shadow-sm";

const EMPTY_CHANNELS: Channel[] = [];

const EMPTY_TEXT: Record<ConversationQueueState, string> = {
  MINE: t("inbox.empty.mine"),
  PENDING: t("inbox.empty.pending"),
  AI: t("inbox.empty.ai"),
  SNOOZED: t("inbox.empty.snoozed"),
  RESOLVED: t("inbox.empty.resolved"),
  ALL: t("inbox.empty.all"),
};

export default function InboxPage() {
  const { user } = useAuth();
  useInboxRealtime(user?.companyId);
  const [selected, setSelected] = useState<Conversation | null>(null);
  const [starting, setStarting] = useState(false);
  const [toIgnore, setToIgnore] = useState<Conversation | null>(null);
  const [channelFilter, setChannelFilter] = useState<ChannelType>("WHATSAPP");
  const [tab, setTab] = useState<ConversationQueueState>("MINE");
  const [query, setQuery] = useState("");
  const [sort, setSort] = useState<InboxSort>("RECENT");
  const [queueId, setQueueId] = useState("");
  const [extra, setExtra] = useState<InboxExtraFilters>({});
  const [searchingMessages, setSearchingMessages] = useState(false);
  const [focus, setFocus] = useState<{ messageId: string; term: string } | null>(null);
  /** null = fora do modo seleção. */
  const [marked, setMarked] = useState<string[] | null>(null);
  const q = useDebouncedValue(query, 300);
  // Abas, busca, ordenação e contatos ignorados são aplicados no servidor.
  const { data: page } = useConversations({
    tab,
    q,
    channelType: channelFilter,
    sort,
    ...(queueId ? { queueId } : {}),
    ...extra,
  });
  const { data: queues = [] } = useQueues();
  const channelsQuery = useChannels();
  const channels = channelsQuery.data ?? EMPTY_CHANNELS;
  const pin = usePinConversation();
  const { can } = useAuthorization();
  const { data: tags = [] } = useContactTags(
    can("contact:read") ? (user?.companyId ?? null) : null,
  );

  const [messageCount, setMessageCount] = useState(MESSAGES_PAGE_SIZE);
  // "/inbox?conversation=<id>": abre a conversa pedida (botão Abrir conversa da ficha).
  const [linked, setLinked] = useState<string | null>(null);
  useEffect(() => {
    const id = new URLSearchParams(window.location.search).get("conversation");
    if (!id) return;
    setLinked(id);
    window.history.replaceState(null, "", window.location.pathname);
  }, []);
  const conversation = useConversation(selected?.id ?? linked, messageCount);
  const linkedData = linked && conversation.data?.id === linked ? conversation.data : null;
  useEffect(() => {
    if (!linkedData || channels.length === 0) return;
    setLinked(null);
    setSelected({ ...linkedData, lastMessage: null });
    const type = channels.find((ch) => ch.id === linkedData.channelId)?.type;
    if (type) setChannelFilter(type);
  }, [linkedData, channels]);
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
  const canAssign = canTakeover || canUpdate;
  const { data: agents = [] } = useInboxAgents(canAssign);
  const bulk = useBulkAction();
  const addIgnored = useAddIgnoredContact();

  const conversations = page?.content ?? [];
  // Só conta o que está na tela: trocar de aba ou filtro não deixa marcação escondida.
  const visibleMarked = marked?.filter((id) => conversations.some((c) => c.id === id)) ?? [];
  const counts = normalizeCounts(page?.counts);

  // Só depois de carregar os canais: sem a lista, não dá para saber se o canal sumiu.
  const selectedChannel = selected
    ? channels.find((ch) => ch.id === selected.channelId)
    : undefined;
  const channelProblem =
    !selected || !channelsQuery.isSuccess
      ? null
      : !selectedChannel
        ? ("removed" as const)
        : selectedChannel.status !== "ACTIVE"
          ? ("inactive" as const)
          : null;
  const channelName = selected
    ? (channels.find((ch) => ch.id === selected.channelId)?.name ?? null)
    : null;

  const handleSelect = (c: Conversation) => {
    if (c.id !== selected?.id) setMessageCount(MESSAGES_PAGE_SIZE);
    setSelected(c);
    setFocus(null);
    if (c.unreadCount > 0) {
      markRead.mutate(c.id);
    }
  };

  const handleSelectHit = (hit: InboxMessageHit, term: string) => {
    handleSelect(hit.conversation);
    // Folga de 10 para a mensagem aparecer com contexto.
    setMessageCount(
      Math.max(
        MESSAGES_PAGE_SIZE,
        Math.ceil((hit.position + 10) / MESSAGES_PAGE_SIZE) * MESSAGES_PAGE_SIZE,
      ),
    );
    setFocus({ messageId: hit.messageId, term });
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
    <div
      className="inline-flex shrink-0 rounded-lg border p-0.5"
      role="group"
      aria-label={t("inbox.channel")}
    >
      {CHANNEL_TYPES.map((type) => (
        <button
          key={type}
          type="button"
          aria-pressed={channelFilter === type}
          className={cn(
            "rounded-md px-2 py-0.5 text-xs font-medium transition-colors",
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
      {/* Celular: um painel por vez. Tablet: lista e conversa. Tela larga: mais o cliente. */}
      <div
        className={cn(
          "grid h-full grid-cols-1 grid-rows-[minmax(0,1fr)] gap-2 md:grid-cols-[300px_minmax(0,1fr)] 2xl:grid-cols-[350px_minmax(0,1fr)]",
          showPanel &&
            "xl:grid-cols-[300px_minmax(0,1fr)_300px] 2xl:grid-cols-[350px_minmax(0,1fr)_340px]",
        )}
      >
        <section
          aria-label={t("inbox.title")}
          className={cn(PANE, "md:flex", selected ? "hidden" : "flex")}
        >
          <InboxHeader
            mine={counts.MINE}
            queue={counts.PENDING}
            withAi={counts.AI}
            actions={
              <span className="flex items-center gap-1">
                {(canSend || canTakeover) && <PauseButton />}
                {canSend && (
                  <Button
                    type="button"
                    variant="outline"
                    size="icon"
                    className="h-8 w-8"
                    aria-label={t("start.title")}
                    title={t("start.title")}
                    onClick={() => setStarting(true)}
                  >
                    <MessageSquarePlus className="h-4 w-4" />
                  </Button>
                )}
              </span>
            }
            channels={channelSwitch}
          />
          {searchingMessages ? (
            <MessageSearch
              channelType={channelFilter}
              queueId={queueId}
              onClose={() => setSearchingMessages(false)}
              onSelect={handleSelectHit}
            />
          ) : (
            <>
              <InboxSearchBar
                query={query}
                onQueryChange={setQuery}
                sort={sort}
                onSortChange={setSort}
                queues={queues}
                queueId={queueId}
                onQueueChange={setQueueId}
                actions={
                  <>
                    <InboxFilters value={extra} onChange={setExtra} agents={agents} tags={tags} />
                    <Button
                      type="button"
                      variant="outline"
                      size="icon"
                      className="h-9 w-9 shrink-0"
                      aria-label={t("msgSearch.open")}
                      title={t("msgSearch.open")}
                      onClick={() => setSearchingMessages(true)}
                    >
                      <MessageSquareText className="h-4 w-4" />
                    </Button>
                    {(canSend || canAssign) && (
                      <Button
                        type="button"
                        variant="outline"
                        size="icon"
                        className="h-9 w-9 shrink-0"
                        aria-label={t("bulk.open")}
                        title={t("bulk.open")}
                        aria-pressed={marked !== null}
                        onClick={() => setMarked(marked === null ? [] : null)}
                      >
                        <ListChecks className="h-4 w-4" />
                      </Button>
                    )}
                  </>
                }
              />
              <InboxTabs value={tab} counts={counts} onChange={setTab} tabs={tabs} />
              {marked !== null && (
                <BulkSelectBar
                  selected={visibleMarked}
                  total={conversations.length}
                  onSelectAll={() => setMarked(conversations.map((c) => c.id))}
                  onClose={() => setMarked(null)}
                  pending={bulk.isPending}
                  agents={agents}
                  queues={queues}
                  canAssign={canAssign}
                  canResolve={canUpdate}
                  onRun={(request) =>
                    // O que falhou continua marcado, para tentar de novo.
                    bulk.mutate(request, {
                      onSuccess: (r) => setMarked(r.failed.map((f) => f.conversationId)),
                    })
                  }
                />
              )}
              <div className="min-h-0 flex-1">
                <ConversationList
                  conversations={conversations}
                  channelType={channelFilter}
                  selection={
                    marked === null
                      ? undefined
                      : {
                          ids: visibleMarked,
                          onToggle: (id) =>
                            setMarked(
                              visibleMarked.includes(id)
                                ? visibleMarked.filter((m) => m !== id)
                                : [...visibleMarked, id],
                            ),
                        }
                  }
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
                  onTogglePin={(c) => pin.mutate({ conversationId: c.id, pinned: !c.pinned })}
                  emptyTitle={query ? t("inbox.empty.searchTitle") : t("inbox.empty.title")}
                  emptyDescription={
                    query
                      ? t("inbox.empty.searchText", { tab: INBOX_TAB_LABELS[tab], query })
                      : EMPTY_TEXT[tab]
                  }
                />
              </div>
            </>
          )}
        </section>
        <section
          aria-label={t("conv.pane")}
          className={cn(PANE, "md:flex", selected ? "flex" : "hidden")}
        >
          <ChatThread
            detail={conversation.data}
            focus={focus}
            isLoading={conversation.isLoading}
            canSend={canSend && !channelProblem}
            channelProblem={channelProblem}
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
        </section>
        {showPanel && conversation.data && (
          <div className={cn(PANE, "hidden xl:block")}>
            <SidePanel conversation={conversation.data} onClose={() => setPanelOpen(false)} />
          </div>
        )}
      </div>

      <Sheet open={sheetOpen && !!conversation.data} onOpenChange={setSheetOpen}>
        <SheetContent side="right" className="p-0" aria-describedby={undefined}>
          <SheetTitle className="sr-only">{t("panel.contactData")}</SheetTitle>
          {conversation.data && <SidePanel conversation={conversation.data} />}
        </SheetContent>
      </Sheet>

      {starting && (
        <StartConversationDialog
          channels={channels}
          onClose={() => setStarting(false)}
          onStarted={(id) => {
            setStarting(false);
            setTab("MINE");
            setSelected(null);
            setLinked(id);
          }}
        />
      )}

      <ConfirmDialog
        open={toIgnore !== null}
        onOpenChange={(open) => !open && setToIgnore(null)}
        title={t("conv.ignore.title")}
        description={t("conv.ignore.text", { phone: toIgnore?.externalPhone ?? "" })}
        confirmLabel={t("conv.ignore.confirm")}
        variant="destructive"
        onConfirm={handleConfirmIgnore}
        isLoading={addIgnored.isPending}
      />
    </>
  );
}
