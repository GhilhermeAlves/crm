import { useState } from "react";
import { X } from "lucide-react";
import { t } from "@/i18n";
import { useDebouncedValue } from "@/hooks/useDebouncedValue";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { DateInput } from "@/components/ui/date-input";
import { useSearchAllMessages } from "../../hooks/useOmnichannel";
import type { ChannelType, InboxMessageHit } from "../../types/omnichannel.types";
import { conversationTitle } from "../../utils/inbox";
import { formatEventDate } from "../../utils/messageDates";

type Props = {
  channelType: ChannelType;
  queueId?: string;
  onClose: () => void;
  onSelect: (hit: InboxMessageHit, term: string) => void;
};

/** Termo destacado na conversa: a frase entre aspas ou a primeira palavra. */
const highlightTerm = (q: string) =>
  /["“]([^"”]+)["”]/.exec(q)?.[1]?.trim() ?? q.replace(/["“”]/g, "").trim().split(/\s+/)[0] ?? "";

/** Busca nas mensagens de todas as conversas; ocupa o lugar da lista. */
export function MessageSearch({ channelType, queueId, onClose, onSelect }: Props) {
  const [query, setQuery] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const q = useDebouncedValue(query, 400);
  const search = useSearchAllMessages({
    q,
    channelType,
    ...(queueId ? { queueId } : {}),
    ...(from ? { from } : {}),
    ...(to ? { to } : {}),
  });
  const searching = q.trim().length >= 2;
  const hits = searching ? (search.data?.content ?? []) : [];
  const total = search.data?.totalElements ?? 0;

  let message: string | null = null;
  if (!searching) message = t("msgSearch.hint");
  else if (search.isError) message = t("find.error");
  else if (search.isLoading) message = t("find.loading");
  else if (hits.length === 0) message = t("find.none");
  else if (total > hits.length) message = t("msgSearch.more", { n: hits.length, total });

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <div className="space-y-2 border-b px-3 pb-3">
        <div className="flex items-center gap-2">
          <Input
            autoFocus
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder={t("msgSearch.placeholder")}
            aria-label={t("msgSearch.open")}
            className="h-9"
          />
          <Button
            type="button"
            variant="ghost"
            size="icon"
            className="h-9 w-9 shrink-0"
            aria-label={t("msgSearch.close")}
            onClick={onClose}
          >
            <X className="h-4 w-4" />
          </Button>
        </div>
        <div className="flex items-center gap-2">
          <DateInput
            type="date"
            className="h-8 text-xs"
            aria-label={t("filter.from")}
            value={from}
            max={to || undefined}
            onChange={(e) => setFrom(e.target.value)}
          />
          <DateInput
            type="date"
            className="h-8 text-xs"
            aria-label={t("filter.to")}
            value={to}
            min={from || undefined}
            onChange={(e) => setTo(e.target.value)}
          />
        </div>
      </div>
      <div className="min-h-0 flex-1 overflow-y-auto">
        <ul className="divide-y">
          {hits.map((hit) => (
            <li key={hit.messageId}>
              <button
                type="button"
                className="w-full px-3 py-2.5 text-left hover:bg-accent/60 focus-visible:bg-accent focus-visible:outline-none"
                onClick={() => onSelect(hit, highlightTerm(q))}
              >
                <span className="flex items-baseline justify-between gap-2">
                  <span className="truncate text-sm font-medium">
                    {conversationTitle(hit.conversation)}
                  </span>
                  <time
                    dateTime={hit.createdAt}
                    className="shrink-0 text-[11px] text-muted-foreground"
                  >
                    {formatEventDate(hit.createdAt)}
                  </time>
                </span>
                <span className="line-clamp-2 text-sm text-muted-foreground">
                  {hit.direction === "OUTBOUND" && `${t("msgSearch.team")}: `}
                  {hit.body}
                </span>
              </button>
            </li>
          ))}
        </ul>
        {message && (
          <p role="status" className="px-3 py-4 text-center text-sm text-muted-foreground">
            {message}
          </p>
        )}
      </div>
    </div>
  );
}
