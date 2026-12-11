import {
  AlarmClock,
  CheckCircle2,
  Clock,
  Inbox,
  Layers,
  Sparkles,
  type LucideIcon,
} from "lucide-react";
import { Tabs, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { cn } from "@/lib/utils";
import {
  INBOX_TAB_LABELS,
  type ConversationQueueState,
  type InboxTabCounts,
} from "../../types/omnichannel.types";
import { INBOX_TABS } from "../../utils/inbox";

const TAB_ICONS: Record<ConversationQueueState, LucideIcon> = {
  MINE: Inbox,
  PENDING: Clock,
  AI: Sparkles,
  SNOOZED: AlarmClock,
  RESOLVED: CheckCircle2,
  ALL: Layers,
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
      <TabsList className="flex h-auto w-full items-stretch justify-start gap-0 overflow-x-auto rounded-none border-b bg-transparent p-0 px-2">
        {tabs.map((tab) => {
          const Icon = TAB_ICONS[tab];
          return (
            <TabsTrigger
              key={tab}
              value={tab}
              // O nome vem primeiro no leitor de tela; na tela, o número fica em cima.
              className="min-w-min flex-auto flex-col-reverse justify-end gap-1 whitespace-normal rounded-none border-b-2 border-transparent px-1 py-2 text-[11px] leading-tight data-[state=active]:border-primary data-[state=active]:bg-transparent data-[state=active]:shadow-none"
            >
              {INBOX_TAB_LABELS[tab]}
              <span className="flex items-center gap-1 text-xs font-semibold tabular-nums">
                <Icon className={cn("h-3.5 w-3.5", tab === value && "text-primary")} aria-hidden />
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
