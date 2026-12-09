import { Tabs, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { cn } from "@/lib/utils";
import {
  INBOX_TAB_LABELS,
  type ConversationQueueState,
  type InboxTabCounts,
} from "../../types/omnichannel.types";
import { INBOX_TABS } from "../../utils/inbox";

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
      <TabsList className="flex h-auto w-full justify-start gap-1 overflow-x-auto rounded-none border-b bg-transparent p-0 px-2">
        {tabs.map((tab) => (
          <TabsTrigger
            key={tab}
            value={tab}
            className="shrink-0 gap-1.5 rounded-none border-b-2 border-transparent px-2 py-2 text-xs data-[state=active]:border-primary data-[state=active]:bg-transparent data-[state=active]:shadow-none"
          >
            {INBOX_TAB_LABELS[tab]}
            <span
              className={cn(
                "rounded-full px-1.5 text-[10px] font-semibold tabular-nums",
                tab === value
                  ? "bg-primary text-primary-foreground"
                  : "bg-muted text-muted-foreground",
              )}
            >
              {counts[tab]}
            </span>
          </TabsTrigger>
        ))}
      </TabsList>
    </Tabs>
  );
}
