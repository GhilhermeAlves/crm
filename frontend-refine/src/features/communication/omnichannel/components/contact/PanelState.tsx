import type { ReactNode } from "react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";

type Props = {
  query: { isLoading: boolean; isError: boolean; refetch: () => unknown };
  children: ReactNode;
};

/** Carregando e erro de uma aba: a falha fica só nela. */
export function PanelState({ query, children }: Props) {
  if (query.isLoading) return <Skeleton className="h-24 w-full" />;
  if (query.isError) {
    return (
      <div role="alert" className="space-y-2 text-sm text-muted-foreground">
        <p>{t("panel.tabError")}</p>
        <Button type="button" variant="outline" size="sm" onClick={() => query.refetch()}>
          {t("panel.retry")}
        </Button>
      </div>
    );
  }
  return <>{children}</>;
}
