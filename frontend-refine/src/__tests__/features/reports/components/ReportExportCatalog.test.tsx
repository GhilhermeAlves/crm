import { beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen } from "@testing-library/react";

import { ReportExportCatalog } from "@/features/reports/components/ReportExportCatalog";
import type { ReportCatalogEntry } from "@/features/reports/export/types";

const catalogState: { data: ReportCatalogEntry[] | undefined; isLoading: boolean } = {
  data: undefined,
  isLoading: false,
};
let enabledModules: string[] = [];

vi.mock("@/features/reports/export/useReportExports", () => ({
  useReportCatalog: () => catalogState,
}));

vi.mock("@/features/identity/modules/hooks/useCompanyModules", () => ({
  useActiveCompanyModules: () => ({
    isEnabled: (module: string) => enabledModules.includes(module),
  }),
}));

const entry = (overrides: Partial<ReportCatalogEntry>): ReportCatalogEntry => ({
  type: "CASH_FLOW",
  slug: "cash-flow",
  label: "Fluxo de caixa",
  description: "Entradas e saídas",
  domain: "FINANCE",
  permission: "finance:read",
  formats: ["PDF"],
  periodMode: "RANGE",
  maxMonths: 12,
  ...overrides,
});

const TRICHOLOGY = entry({
  type: "TRICHOLOGY_EXAMS",
  slug: "trichology-exams",
  label: "Exames tricológicos",
  domain: "CLINICAL",
  permission: "trichology:read",
});

describe("ReportExportCatalog", () => {
  beforeEach(() => {
    catalogState.data = [entry({}), TRICHOLOGY];
    catalogState.isLoading = false;
    enabledModules = ["TRICHOLOGY"];
  });

  it("lista os relatórios do catálogo, incluindo exames tricológicos", () => {
    render(<ReportExportCatalog companyId="c1" />);

    expect(screen.getByText("Fluxo de caixa").closest("a")?.getAttribute("href")).toBe(
      "/reports/export/cash-flow",
    );
    expect(screen.getByText("Exames tricológicos").closest("a")?.getAttribute("href")).toBe(
      "/reports/export/trichology-exams",
    );
  });

  it("esconde o relatório tricológico quando o módulo está desligado", () => {
    enabledModules = [];
    render(<ReportExportCatalog companyId="c1" />);

    expect(screen.getByText("Fluxo de caixa")).toBeTruthy();
    expect(screen.queryByText("Exames tricológicos")).toBeNull();
  });
});
