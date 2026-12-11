import type { ReactNode } from "react";
import { t } from "@/i18n";
import { ArrowDownWideNarrow, ArrowUpNarrowWide, Search, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import type { InboxQueue, InboxSort } from "../../types/omnichannel.types";
import { QueueSelect } from "./QueueSelect";

type Props = {
  query: string;
  onQueryChange: (query: string) => void;
  sort: InboxSort;
  onSortChange: (sort: InboxSort) => void;
  /** Filtro por fila; some quando não há filas cadastradas. */
  queues?: InboxQueue[];
  queueId?: string;
  onQueueChange?: (queueId: string) => void;
  /** Botões extras, antes da ordenação. */
  actions?: ReactNode;
};

export function InboxSearchBar({
  query,
  onQueryChange,
  sort,
  onSortChange,
  queues = [],
  queueId = "",
  onQueueChange,
  actions,
}: Props) {
  const recent = sort === "RECENT";
  return (
    <div className="flex flex-wrap items-center gap-2 px-3 pb-2">
      <div className="relative basis-full">
        <Search className="pointer-events-none absolute left-2.5 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground" />
        <Input
          value={query}
          onChange={(e) => onQueryChange(e.target.value)}
          placeholder={t("inbox.search")}
          aria-label={t("inbox.searchLabel")}
          className="h-9 rounded-xl pl-8 pr-8"
        />
        {query && (
          <button
            type="button"
            aria-label={t("inbox.searchClear")}
            className="absolute right-2 top-1/2 -translate-y-1/2 text-muted-foreground hover:text-foreground"
            onClick={() => onQueryChange("")}
          >
            <X className="h-4 w-4" />
          </button>
        )}
      </div>
      {onQueueChange && queues.length > 0 && (
        <QueueSelect
          queues={queues}
          value={queueId}
          onChange={onQueueChange}
          emptyLabel={t("inbox.filter.allSectors")}
          ariaLabel={t("inbox.filter.sector")}
          className="w-0 min-w-24 flex-1"
        />
      )}
      {actions}
      <Button
        type="button"
        variant="outline"
        size="icon"
        className="h-9 w-9 shrink-0"
        aria-label={recent ? t("inbox.sort.recent") : t("inbox.sort.oldest")}
        title={recent ? t("inbox.sort.recent") : t("inbox.sort.oldest")}
        onClick={() => onSortChange(recent ? "OLDEST" : "RECENT")}
      >
        {recent ? (
          <ArrowDownWideNarrow className="h-4 w-4" />
        ) : (
          <ArrowUpNarrowWide className="h-4 w-4" />
        )}
      </Button>
    </div>
  );
}
