"use client";

import { useEffect, useState } from "react";
import { Loader2, Sparkles, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { useSaveFaqs, useSuggestFaqs } from "../../hooks/useAgents";
import type { KnowledgeDocument } from "../../types/agents.types";

type Row = { question: string; answer: string; keep: boolean };

/** Perguntas só saem de textos e arquivos já lidos (não de FAQ, site ou vídeo). */
export function canGenerateFaqs(d: KnowledgeDocument) {
  return (d.sourceType === "TEXT" || d.sourceType === "FILE") && d.processingStatus === "READY";
}

/**
 * Gera perguntas frequentes a partir de um documento da base. A IA sugere; a pessoa marca, corrige ou
 * remove cada uma e só as marcadas são gravadas como FAQ do mesmo agente.
 */
export function FaqGeneratorDialog({
  document,
  open,
  onOpenChange,
}: {
  document: KnowledgeDocument | null;
  open: boolean;
  onOpenChange: (v: boolean) => void;
}) {
  const suggest = useSuggestFaqs();
  const save = useSaveFaqs();
  const [rows, setRows] = useState<Row[]>([]);
  const [partial, setPartial] = useState(false);
  const [generated, setGenerated] = useState(false);

  useEffect(() => {
    if (!open) {
      setRows([]);
      setPartial(false);
      setGenerated(false);
    }
  }, [open]);

  if (!document) return null;

  const generate = () =>
    suggest.mutate(document.id, {
      onSuccess: (r) => {
        setRows(r.items.map((i) => ({ ...i, keep: true })));
        setPartial(r.partial);
        setGenerated(true);
      },
    });

  const update = (index: number, patch: Partial<Row>) =>
    setRows((prev) => prev.map((r, i) => (i === index ? { ...r, ...patch } : r)));

  const chosen = rows.filter((r) => r.keep && r.question.trim() && r.answer.trim());

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>Gerar perguntas de “{document.title}”</DialogTitle>
          <DialogDescription>
            A IA lê o documento e sugere perguntas que os clientes fariam, com a resposta tirada do
            texto. Revise antes de salvar. Usa créditos de IA.
          </DialogDescription>
        </DialogHeader>

        {!generated ? (
          <div className="flex flex-col items-center gap-3 py-6">
            <Button type="button" onClick={generate} disabled={suggest.isPending}>
              {suggest.isPending ? (
                <Loader2 className="mr-2 h-4 w-4 animate-spin" />
              ) : (
                <Sparkles className="mr-2 h-4 w-4" />
              )}
              {suggest.isPending ? "Lendo o documento…" : "Gerar sugestões"}
            </Button>
          </div>
        ) : rows.length === 0 ? (
          <p className="py-6 text-center text-sm text-muted-foreground">
            A IA não achou perguntas novas neste documento.
          </p>
        ) : (
          <div className="max-h-[55vh] space-y-3 overflow-auto pr-1">
            {partial && (
              <p className="rounded bg-muted p-2 text-xs text-muted-foreground">
                Documento grande: as sugestões vêm do começo dele. O documento inteiro continua na
                base e a IA consulta todos os trechos ao responder.
              </p>
            )}
            {rows.map((r, i) => (
              <div key={i} className="flex gap-2 rounded-lg border p-3">
                <Checkbox
                  checked={r.keep}
                  aria-label={`Salvar a pergunta ${i + 1}`}
                  onCheckedChange={(v) => update(i, { keep: v === true })}
                  className="mt-2"
                />
                <div className="flex-1 space-y-2">
                  <Input
                    value={r.question}
                    maxLength={200}
                    aria-label={`Pergunta ${i + 1}`}
                    onChange={(e) => update(i, { question: e.target.value })}
                  />
                  <Textarea
                    rows={2}
                    value={r.answer}
                    maxLength={2000}
                    aria-label={`Resposta ${i + 1}`}
                    onChange={(e) => update(i, { answer: e.target.value })}
                  />
                </div>
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  aria-label={`Descartar a pergunta ${i + 1}`}
                  onClick={() => setRows((prev) => prev.filter((_, j) => j !== i))}
                >
                  <Trash2 className="h-4 w-4" />
                </Button>
              </div>
            ))}
          </div>
        )}

        <DialogFooter>
          <Button type="button" variant="ghost" onClick={() => onOpenChange(false)}>
            Cancelar
          </Button>
          {generated && rows.length > 0 && (
            <Button
              type="button"
              disabled={chosen.length === 0 || save.isPending}
              onClick={() =>
                save.mutate(
                  {
                    documentId: document.id,
                    items: chosen.map((r) => ({
                      question: r.question.trim(),
                      answer: r.answer.trim(),
                    })),
                  },
                  { onSuccess: () => onOpenChange(false) },
                )
              }
            >
              {save.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
              Salvar {chosen.length} {chosen.length === 1 ? "pergunta" : "perguntas"}
            </Button>
          )}
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
