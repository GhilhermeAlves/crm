"use client";

import { useRef, useState } from "react";
import { Download, Upload } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle } from "@/components/ui/dialog";
import type { ProductImportResult } from "../types";
import { TEMPLATE_CSV } from "../types";

function downloadTemplate() {
  const blob = new Blob(["﻿" + TEMPLATE_CSV], { type: "text/csv;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = "modelo-produtos.csv";
  a.click();
  URL.revokeObjectURL(url);
}

export function ImportProductsDialog({
  open,
  onOpenChange,
  importing,
  result,
  error,
  onFile,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  importing?: boolean;
  result: ProductImportResult | null;
  error: string | null;
  onFile: (file: File) => void;
}) {
  const ref = useRef<HTMLInputElement>(null);
  const [over, setOver] = useState(false);
  const pick = (file?: File) => {
    if (file) onFile(file);
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-xl">
        <div className="flex items-start gap-3">
          <Upload className="mt-1 h-4 w-4" aria-hidden />
          <div>
            <DialogTitle>Importar produtos</DialogTitle>
            <DialogDescription>Aceita planilhas .csv e .xlsx</DialogDescription>
          </div>
        </div>

        <button
          type="button"
          disabled={importing}
          onClick={() => ref.current?.click()}
          onDragOver={(e) => {
            e.preventDefault();
            setOver(true);
          }}
          onDragLeave={() => setOver(false)}
          onDrop={(e) => {
            e.preventDefault();
            setOver(false);
            pick(e.dataTransfer.files[0]);
          }}
          className={`flex w-full flex-col items-center gap-1 rounded-lg border border-dashed p-8 text-center text-sm hover:bg-muted/40 ${over ? "bg-muted/60" : ""}`}
        >
          <Upload className="h-5 w-5 text-muted-foreground" aria-hidden />
          <span className="font-medium">
            {importing ? "Importando…" : "Arraste sua planilha ou clique para escolher"}
          </span>
          <span className="text-xs text-muted-foreground">
            CSV ou Excel (.xlsx), até 500 produtos por vez.
          </span>
        </button>
        <input
          ref={ref}
          type="file"
          accept=".csv,.xlsx,text/csv,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
          className="hidden"
          data-testid="import-input"
          onChange={(e) => {
            pick(e.target.files?.[0]);
            e.target.value = "";
          }}
        />

        {error && <p className="text-sm text-destructive">{error}</p>}
        {result && (
          <div className="space-y-1 rounded-lg border p-3 text-sm">
            <p className="font-medium">
              {result.created === 1
                ? "1 produto importado"
                : `${result.created} produtos importados`}
              {result.errors.length > 0 && ` · ${result.errors.length} com erro`}
            </p>
            <ul className="max-h-40 space-y-0.5 overflow-y-auto text-xs text-muted-foreground">
              {result.errors.map((e) => (
                <li key={e.line}>
                  Linha {e.line}: {e.message}
                </li>
              ))}
            </ul>
          </div>
        )}

        <div className="flex items-center justify-between gap-3 rounded-lg border p-3">
          <div className="text-sm">
            <p className="font-medium">Não tem uma planilha?</p>
            <p className="text-xs text-muted-foreground">
              Baixe o modelo, preencha e envie. Colunas: nome, descrição, categoria, preço, código,
              código de barras e estoque.
            </p>
          </div>
          <Button type="button" variant="outline" size="sm" onClick={downloadTemplate}>
            <Download className="mr-1.5 h-3.5 w-3.5" /> Baixar modelo
          </Button>
        </div>

        <div className="flex justify-end">
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            {result ? "Fechar" : "Cancelar"}
          </Button>
        </div>
      </DialogContent>
    </Dialog>
  );
}
