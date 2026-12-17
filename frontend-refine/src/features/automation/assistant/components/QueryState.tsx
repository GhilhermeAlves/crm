import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";

type Query = { isLoading: boolean; isError: boolean; refetch: () => unknown };

/** Carregando ou falha; quem chama mostra o conteúdo quando há dados. */
export function QueryState({ query }: { query: Query }) {
  if (query.isLoading) {
    return (
      <div className="w-full space-y-3" aria-label="Carregando">
        <Skeleton className="h-24 w-full" />
        <Skeleton className="h-24 w-full" />
      </div>
    );
  }
  if (!query.isError) return null;
  return (
    <div className="flex w-full flex-wrap items-center justify-between gap-2 rounded-lg border p-4 text-sm">
      <span>Não foi possível carregar. Verifique a conexão e tente de novo.</span>
      <Button size="sm" variant="outline" onClick={() => query.refetch()}>
        Tentar de novo
      </Button>
    </div>
  );
}
