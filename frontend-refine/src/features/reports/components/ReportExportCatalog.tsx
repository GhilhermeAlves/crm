import Link from "next/link";
import { FileSpreadsheet } from "lucide-react";

import { Card } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { useActiveCompanyModules } from "@/features/identity/modules/hooks/useCompanyModules";
import type { CompanyModuleName } from "@/features/identity/modules/types/modules.types";
import { useReportCatalog } from "@/features/reports/export/useReportExports";
import type { ReportExportType } from "@/features/reports/export/types";
import { ROUTES } from "@/lib/constants";

/** Relatórios que só fazem sentido com um módulo específico ligado. */
const REQUIRED_MODULE: Partial<Record<ReportExportType, CompanyModuleName>> = {
  TRICHOLOGY_EXAMS: "TRICHOLOGY",
};

type ReportExportCatalogProps = {
  companyId: string | null;
};

/**
 * Relatórios para baixar (PDF/planilha), vindos do catálogo do backend — que já
 * filtra pelas permissões do usuário. Substitui o antigo submenu de Relatórios.
 */
export function ReportExportCatalog({ companyId }: ReportExportCatalogProps) {
  const catalog = useReportCatalog(companyId);
  const { isEnabled } = useActiveCompanyModules();

  const entries = (catalog.data ?? []).filter((entry) => {
    const requiredModule = REQUIRED_MODULE[entry.type];
    return !requiredModule || isEnabled(requiredModule);
  });

  if (!catalog.isLoading && entries.length === 0) return null;

  return (
    <section className="space-y-3">
      <h2 className="text-base font-semibold">Relatórios para exportar</h2>
      <div className="grid gap-4 sm:grid-cols-2">
        {catalog.isLoading
          ? Array.from({ length: 4 }, (_, index) => <Skeleton key={index} className="h-[76px]" />)
          : entries.map((entry) => (
              <Link
                key={entry.slug}
                href={`${ROUTES.REPORTS_EXPORT}/${entry.slug}`}
                className="group focus:outline-none"
              >
                <Card className="flex h-full items-center gap-4 p-4 transition-colors group-hover:border-primary/40 group-hover:bg-muted/40 group-focus-visible:ring-2 group-focus-visible:ring-ring">
                  <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-md bg-muted">
                    <FileSpreadsheet className="h-5 w-5 text-muted-foreground" />
                  </span>
                  <span className="min-w-0 flex-1">
                    <span className="block text-sm font-semibold">{entry.label}</span>
                    <span className="block text-xs text-muted-foreground">{entry.description}</span>
                  </span>
                </Card>
              </Link>
            ))}
      </div>
    </section>
  );
}
