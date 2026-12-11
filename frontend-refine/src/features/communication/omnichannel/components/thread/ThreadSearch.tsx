"use client";

import { t } from "@/i18n";
import { useEffect, useState } from "react";
import { ChevronDown, ChevronUp, Loader2, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { useDebouncedValue } from "@/hooks/useDebouncedValue";
import { useMessageSearch } from "../../hooks/useOmnichannel";
import type { MessageSearchResult } from "../../types/omnichannel.types";

type Props = {
  conversationId: string;
  /** Mensagem atual (null = nenhuma) e o termo a destacar. */
  onFocus: (match: MessageSearchResult | null, term: string) => void;
  onClose: () => void;
};

/** Pesquisa dentro da conversa: do resultado mais novo para o mais antigo. */
export function ThreadSearch({ conversationId, onFocus, onClose }: Props) {
  const [query, setQuery] = useState("");
  const [index, setIndex] = useState(0);
  const term = useDebouncedValue(query, 300).trim();
  const { data, isFetching, isError } = useMessageSearch(conversationId, term);
  const active = term.length >= 2;
  const matches = active ? (data ?? []) : [];
  const current = matches[index] ?? null;

  useEffect(() => setIndex(0), [term]);

  useEffect(() => {
    onFocus(current, active ? term : "");
    // Só quando muda o resultado ou o termo; onFocus é recriado a cada render.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [current?.id, term]);

  const move = (step: number) => {
    if (matches.length > 0) setIndex((i) => (i + step + matches.length) % matches.length);
  };

  const status = !active
    ? ""
    : isError
      ? t("find.error")
      : matches.length > 0
        ? t("find.position", { n: index + 1, total: matches.length })
        : isFetching
          ? ""
          : t("find.none");

  return (
    <div role="search" className="flex items-center gap-1 border-b px-3 py-2">
      <Input
        autoFocus
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        onKeyDown={(e) => {
          if (e.key === "Escape") onClose();
          if (e.key === "Enter") {
            e.preventDefault();
            move(e.shiftKey ? -1 : 1);
          }
        }}
        placeholder={t("find.placeholder")}
        aria-label={t("find.label")}
        className="h-8"
      />
      <span
        aria-live="polite"
        className="min-w-20 shrink-0 text-center text-xs text-muted-foreground"
      >
        {active && isFetching && matches.length === 0 && (
          <Loader2 className="mx-auto h-3 w-3 animate-spin" aria-label={t("find.loading")} />
        )}
        {status}
      </span>
      <Button
        type="button"
        variant="ghost"
        size="icon"
        className="h-8 w-8"
        aria-label={t("find.older")}
        disabled={matches.length < 2}
        onClick={() => move(1)}
      >
        <ChevronUp className="h-4 w-4" />
      </Button>
      <Button
        type="button"
        variant="ghost"
        size="icon"
        className="h-8 w-8"
        aria-label={t("find.newer")}
        disabled={matches.length < 2}
        onClick={() => move(-1)}
      >
        <ChevronDown className="h-4 w-4" />
      </Button>
      <Button
        type="button"
        variant="ghost"
        size="icon"
        className="h-8 w-8"
        aria-label={t("find.close")}
        onClick={onClose}
      >
        <X className="h-4 w-4" />
      </Button>
    </div>
  );
}
