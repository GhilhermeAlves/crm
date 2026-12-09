import { ArrowDownWideNarrow, ArrowUpNarrowWide, Search, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import type { InboxSort } from "../../types/omnichannel.types";

type Props = {
  query: string;
  onQueryChange: (query: string) => void;
  sort: InboxSort;
  onSortChange: (sort: InboxSort) => void;
};

export function InboxSearchBar({ query, onQueryChange, sort, onSortChange }: Props) {
  const recent = sort === "RECENT";
  return (
    <div className="flex items-center gap-2 px-3 pb-2">
      <div className="relative flex-1">
        <Search className="pointer-events-none absolute left-2.5 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground" />
        <Input
          value={query}
          onChange={(e) => onQueryChange(e.target.value)}
          placeholder="Nome ou telefone"
          aria-label="Buscar conversas por nome ou telefone"
          className="h-9 pl-8 pr-8"
        />
        {query && (
          <button
            type="button"
            aria-label="Limpar busca"
            className="absolute right-2 top-1/2 -translate-y-1/2 text-muted-foreground hover:text-foreground"
            onClick={() => onQueryChange("")}
          >
            <X className="h-4 w-4" />
          </button>
        )}
      </div>
      <Button
        type="button"
        variant="outline"
        size="icon"
        className="h-9 w-9 shrink-0"
        aria-label={recent ? "Mais recentes primeiro" : "Mais antigas primeiro"}
        title={recent ? "Mais recentes primeiro" : "Mais antigas primeiro"}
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
