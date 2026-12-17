"use client";

import { useState } from "react";
import { format, subMonths } from "date-fns";
import { FileSpreadsheet, FileText, Loader2, Printer } from "lucide-react";

import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Label } from "@/components/ui/label";
import { DateInput } from "@/components/ui/date-input";
import { resolveReportPeriod } from "@/features/finance/components/reports/report-period";

import type { ExportFormat, ReportExportDefinition, ReportExportRequest } from "./types";

type ReportExportFormProps = {
  definition: ReportExportDefinition;
  isSubmitting: boolean;
  onSubmit: (request: ReportExportRequest) => void;
};

const SHORTCUTS = [
  { key: "this-month", label: "Este mês" },
  { key: "last-month", label: "Mês passado" },
  { key: "last-3-months", label: "Últimos 3 meses" },
] as const;

/** Botões por formato; só aparecem os que o catálogo do relatório aceita. */
const FORMAT_BUTTONS = [
  { format: "PDF", label: "Imprimir (PDF)", icon: Printer, variant: "default" },
  { format: "XLSX", label: "Exportar (Excel)", icon: FileSpreadsheet, variant: "outline" },
  { format: "CSV", label: "Exportar (CSV)", icon: FileText, variant: "outline" },
] as const satisfies ReadonlyArray<{
  format: ExportFormat;
  label: string;
  icon: typeof Printer;
  variant: "default" | "outline";
}>;

/** Escolha do período e dos botões Imprimir (PDF) / Exportar (Excel) / Exportar (CSV). */
export function ReportExportForm({ definition, isSubmitting, onSubmit }: ReportExportFormProps) {
  const initialRange = resolveReportPeriod("last-month");
  const [month, setMonth] = useState(() => format(subMonths(new Date(), 1), "yyyy-MM"));
  const [from, setFrom] = useState(initialRange.from);
  const [to, setTo] = useState(initialRange.to);
  const [pendingFormat, setPendingFormat] = useState<ExportFormat | null>(null);

  const isMonth = definition.period === "month";
  const rangeInvalid = !isMonth && (!from || !to || to < from);
  const disabled = isSubmitting || (isMonth ? !month : rangeInvalid);

  const submit = (exportFormat: ExportFormat) => {
    setPendingFormat(exportFormat);
    onSubmit(
      isMonth
        ? { type: definition.type, format: exportFormat, month }
        : { type: definition.type, format: exportFormat, from, to },
    );
  };

  return (
    <Card className="space-y-5 p-5">
      <section className="space-y-3">
        <h2 className="text-sm font-semibold">Período</h2>
        {isMonth ? (
          <div className="max-w-xs space-y-1.5">
            <Label htmlFor="report-month">Mês de referência</Label>
            <DateInput
              id="report-month"
              type="month"
              value={month}
              onChange={(event) => setMonth(event.target.value)}
            />
          </div>
        ) : (
          <>
            <div className="flex flex-wrap gap-2">
              {SHORTCUTS.map((shortcut) => (
                <Button
                  key={shortcut.key}
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => {
                    const range = resolveReportPeriod(shortcut.key);
                    setFrom(range.from);
                    setTo(range.to);
                  }}
                >
                  {shortcut.label}
                </Button>
              ))}
            </div>
            <div className="grid max-w-md grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label htmlFor="report-from">De</Label>
                <DateInput
                  id="report-from"
                  type="date"
                  value={from}
                  onChange={(event) => setFrom(event.target.value)}
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="report-to">Até</Label>
                <DateInput
                  id="report-to"
                  type="date"
                  value={to}
                  onChange={(event) => setTo(event.target.value)}
                />
              </div>
            </div>
            {rangeInvalid && (
              <p className="text-xs text-destructive">
                A data final deve ser igual ou posterior à inicial.
              </p>
            )}
          </>
        )}
      </section>

      <div className="flex flex-col gap-2 sm:flex-row">
        {FORMAT_BUTTONS.filter((button) => definition.formats.includes(button.format)).map(
          ({ format: buttonFormat, label, icon: Icon, variant }) => (
            <Button
              key={buttonFormat}
              type="button"
              variant={variant}
              disabled={disabled}
              onClick={() => submit(buttonFormat)}
            >
              {isSubmitting && pendingFormat === buttonFormat ? (
                <Loader2 className="h-4 w-4 animate-spin" />
              ) : (
                <Icon className="h-4 w-4" />
              )}
              {label}
            </Button>
          ),
        )}
      </div>
      <p className="text-xs text-muted-foreground">
        O arquivo é gerado em segundo plano. Quando ficar pronto, o link de download aparece no sino
        de notificações.
      </p>
    </Card>
  );
}
