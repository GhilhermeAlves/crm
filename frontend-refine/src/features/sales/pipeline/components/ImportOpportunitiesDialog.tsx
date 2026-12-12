"use client";

import { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { t } from "@/i18n";
import api from "@/lib/api";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";

type Result = { created: number; errors: string[] };

const TEMPLATE = "titulo,nome,telefone,valor,etapa\nImplante,Maria Souza,11999998888,1500,\n";

/** "Importar oportunidades": CSV com titulo, nome, telefone, valor e etapa. */
export function ImportOpportunitiesDialog({
  companyId,
  pipelineId,
  onClose,
}: {
  companyId: string;
  pipelineId: string;
  onClose: () => void;
}) {
  const queryClient = useQueryClient();
  const [file, setFile] = useState<File | null>(null);
  const run = useMutation({
    mutationFn: async (csv: File) => {
      const form = new FormData();
      form.append("file", csv);
      const r = await api.post<Result>(
        `/companies/${companyId}/pipelines/${pipelineId}/opportunities/import`,
        form,
        { headers: { "Content-Type": null } },
      );
      return r.data;
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["opportunities"] }),
  });

  const downloadTemplate = () => {
    const url = URL.createObjectURL(new Blob([TEMPLATE], { type: "text/csv" }));
    const a = document.createElement("a");
    a.href = url;
    a.download = "modelo-oportunidades.csv";
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t("funnel.import.title")}</DialogTitle>
          <DialogDescription>{t("funnel.import.text")}</DialogDescription>
        </DialogHeader>
        <Button
          variant="link"
          size="sm"
          className="h-auto justify-start p-0"
          onClick={downloadTemplate}
        >
          {t("funnel.import.template")}
        </Button>
        <Input
          type="file"
          accept=".csv,text/csv"
          aria-label={t("funnel.import.file")}
          onChange={(e) => setFile(e.target.files?.[0] ?? null)}
        />
        {run.data && (
          <div role="status" className="space-y-1 text-sm">
            <p>{t("funnel.import.done", { n: run.data.created })}</p>
            {run.data.errors.length > 0 && (
              <ul className="max-h-40 list-disc overflow-y-auto pl-5 text-xs text-destructive">
                {run.data.errors.map((error) => (
                  <li key={error}>{error}</li>
                ))}
              </ul>
            )}
          </div>
        )}
        {run.isError && (
          <p role="alert" className="text-sm text-destructive">
            {t("funnel.import.error")}
          </p>
        )}
        <DialogFooter>
          <Button variant="outline" onClick={onClose}>
            {t("common.cancel")}
          </Button>
          <Button disabled={!file || run.isPending} onClick={() => file && run.mutate(file)}>
            {t("funnel.import.run")}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
