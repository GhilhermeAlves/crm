import { t } from "@/i18n";
import { Tabs, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { cn } from "@/lib/utils";
import {
  INBOX_TAB_LABELS,
  type ConversationQueueState,
  type InboxTabCounts,
} from "../../types/omnichannel.types";
import { INBOX_TABS } from "../../utils/inbox";
import { TAB_ICONS } from "./TabIcons";

/** Nomes curtos: as seis abas cabem na lista mais estreita sem cortar. */
const TAB_SHORT: Record<ConversationQueueState, string> = {
  MINE: t("inbox.tabShort.mine"),
  PENDING: t("inbox.tabShort.pending"),
  AI: t("inbox.tabShort.ai"),
  SNOOZED: t("inbox.tabShort.snoozed"),
  RESOLVED: t("inbox.tabShort.resolved"),
  ALL: t("inbox.tabShort.all"),
};

type Props = {
  value: ConversationQueueState;
  counts: InboxTabCounts;
  onChange: (tab: ConversationQueueState) => void;
  /** Abas visíveis (Todos só para quem gerencia o Inbox). */
  tabs?: ConversationQueueState[];
};

export function InboxTabs({ value, counts, onChange, tabs = INBOX_TABS }: Props) {
  return (
    <Tabs value={value} onValueChange={(v) => onChange(v as ConversationQueueState)}>
      {/* Uma coluna por aba, sem rolagem: cabe na lista mais estreita (300px). */}
      <TabsList
        className="grid h-auto w-full items-stretch gap-0 rounded-none border-b bg-transparent p-0"
        style={{ gridTemplateColumns: `repeat(${tabs.length}, minmax(0, 1fr))` }}
      >
        {tabs.map((tab) => {
          const Icon = TAB_ICONS[tab];
          return (
            <TabsTrigger
              key={tab}
              value={tab}
              // O nome vem primeiro no leitor de tela; na tela, o número fica em cima.
              title={INBOX_TAB_LABELS[tab]}
              aria-label={`${INBOX_TAB_LABELS[tab]}: ${counts[tab]}`}
              className="min-w-0 flex-col-reverse justify-end gap-1 rounded-none border-b-2 border-transparent px-0 pb-1.5 pt-2 text-[10px] leading-none tracking-tighter data-[state=active]:border-primary data-[state=active]:bg-transparent data-[state=active]:font-semibold data-[state=active]:text-foreground data-[state=active]:shadow-none"
            >
              <span className="block w-full truncate">{TAB_SHORT[tab]}</span>
              <span className="flex items-center gap-1 text-xs font-semibold tabular-nums">
                <Icon
                  className={cn("h-[18px] w-[18px] shrink-0", tab === value && "text-primary")}
                />
                <span
                  className={cn(
                    tab === "PENDING" &&
                      counts[tab] > 0 &&
                      "rounded-md border border-orange-400/60 bg-orange-500/10 px-1 text-orange-600 dark:text-orange-400",
                  )}
                >
                  {counts[tab]}
                </span>
              </span>
            </TabsTrigger>
          );
        })}
      </TabsList>
    </Tabs>
  );
}
