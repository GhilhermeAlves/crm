"use client";

import { useState } from "react";
import Link from "next/link";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { Loader2, Plus, Printer, Sparkles, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { centsToBRL } from "@/features/finance/utils/money";
import { budgetName } from "@/features/clinical/budgets/utils/budget-name";
import { TrichologyService } from "../services/trichology.service";
import type { AssessmentDetail, CatalogOption, PlanSuggestion } from "../types/trichology.types";

type Row = {
  key: string;
  catalogItemId: string;
  sessions: number;
  priceCents: number;
  reason: string;
};

const MONTHS = [0, 3, 6, 9, 12];

function errorMessage(error: unknown, fallback: string) {
  return (
    (error as { response?: { data?: { message?: string } } })?.response?.data?.message ?? fallback
  );
}

/** Parte 3: o Copiloto sugere o plano; o profissional ajusta e gera o orçamento e o retorno. */
export function PlanStep({
  companyId,
  contactId,
  assessment,
}: {
  companyId: string;
  contactId: string;
  assessment: AssessmentDetail;
}) {
  const queryClient = useQueryClient();
  const [catalog, setCatalog] = useState<CatalogOption[]>([]);
  const [rows, setRows] = useState<Row[]>([]);
  const [months, setMonths] = useState(6);
  const [notes, setNotes] = useState<string | null>(null);

  const suggest = useMutation({
    mutationFn: () => TrichologyService.planSuggestion(companyId, contactId, assessment.id),
    onSuccess: (s: PlanSuggestion) => {
      setCatalog(s.catalog);
      setRows(
        s.items.map((i) => ({
          key: crypto.randomUUID(),
          catalogItemId: i.catalogItemId,
          sessions: i.sessions,
          priceCents: i.priceCents,
          reason: i.reason ?? "",
        })),
      );
      setMonths(s.reassessmentMonths ?? 6);
      setNotes(s.notes);
      if (s.items.length === 0) toast.info("Sem sugestão automática. Monte o plano abaixo.");
    },
    onError: (e) => toast.error(errorMessage(e, "Não foi possível sugerir o plano")),
  });

  const apply = useMutation({
    mutationFn: () =>
      TrichologyService.applyPlan(companyId, contactId, assessment.id, {
        items: rows.map((r) => ({
          catalogItemId: r.catalogItemId,
          sessions: r.sessions,
          priceCents: r.priceCents,
        })),
        reassessmentMonths: months > 0 ? months : null,
        title,
        notes:
          rows
            .filter((r) => r.reason.trim())
            .map((r) => `${optionName(r.catalogItemId)}: ${r.reason.trim()}`)
            .join("\n") || null,
      }),
    onSuccess: (result) => {
      queryClient.invalidateQueries({
        predicate: (q) => q.queryKey.some((part) => part === contactId),
      });
      toast.success(`Orçamento gerado com ${result.procedures} procedimento(s) a realizar`);
      if (result.recallWarning) toast.warning(result.recallWarning);
      else if (result.recallCreated)
        toast.success(`Retorno de reavaliação criado em ${months} meses`);
    },
    onError: (e) => toast.error(errorMessage(e, "Não foi possível gerar o orçamento")),
  });

  const optionName = (id: string) => catalog.find((c) => c.catalogItemId === id)?.name ?? "";
  const patch = (key: string, p: Partial<Row>) =>
    setRows((cur) => cur.map((r) => (r.key === key ? { ...r, ...p } : r)));
  const title = budgetName(rows.map((r) => optionName(r.catalogItemId)));
  const total = rows.reduce((sum, r) => sum + r.sessions * r.priceCents, 0);
  const ready = rows.length > 0 && rows.every((r) => r.catalogItemId && r.sessions > 0);

  return (
    <div className="space-y-5">
      {assessment.treatmentBudgetId && (
        <section className="flex flex-wrap items-center justify-between gap-2 rounded-md border bg-muted/30 p-3 text-sm">
          <span>Orçamento do plano gerado.</span>
          <div className="flex flex-wrap gap-2">
            <Button asChild size="sm" variant="outline">
              <Link href={`/patients/${contactId}/orcamentos`}>Ver orçamentos</Link>
            </Button>
            <Button asChild size="sm">
              <Link
                href={`/patients/${contactId}/tricoscopia/${assessment.id}/fechamento`}
                target="_blank"
              >
                <Printer className="mr-1.5 h-4 w-4" /> Imprimir fechamento
              </Link>
            </Button>
          </div>
        </section>
      )}

      <section className="space-y-2">
        <p className="text-sm text-muted-foreground">
          O Copiloto sugere procedimentos do catálogo, sessões e reavaliação a partir do exame.
          Revise antes de gerar o orçamento.
        </p>
        <Button type="button" onClick={() => suggest.mutate()} disabled={suggest.isPending}>
          {suggest.isPending ? (
            <Loader2 className="mr-2 h-4 w-4 animate-spin" />
          ) : (
            <Sparkles className="mr-2 h-4 w-4" />
          )}
          {rows.length > 0 ? "Sugerir de novo" : "Sugerir plano"}
        </Button>
        {notes && <p className="rounded-md border bg-muted/30 p-3 text-sm">{notes}</p>}
      </section>

      {catalog.length > 0 && (
        <section className="space-y-3">
          {rows.map((r) => (
            <div key={r.key} className="space-y-2 rounded-md border p-3">
              <div className="flex flex-wrap items-end gap-2">
                <div className="min-w-[14rem] flex-1 space-y-1">
                  <Label>Procedimento</Label>
                  <Select
                    value={r.catalogItemId}
                    onValueChange={(v) =>
                      patch(r.key, {
                        catalogItemId: v,
                        priceCents: catalog.find((c) => c.catalogItemId === v)?.priceCents ?? 0,
                      })
                    }
                  >
                    <SelectTrigger>
                      <SelectValue placeholder="Escolha o procedimento" />
                    </SelectTrigger>
                    <SelectContent>
                      {catalog.map((c) => (
                        <SelectItem key={c.catalogItemId} value={c.catalogItemId}>
                          {c.name}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </div>
                <div className="w-24 space-y-1">
                  <Label>Sessões</Label>
                  <Input
                    type="number"
                    min={1}
                    max={24}
                    value={r.sessions}
                    onChange={(e) =>
                      patch(r.key, {
                        sessions: Math.max(1, Math.min(24, Number(e.target.value) || 1)),
                      })
                    }
                  />
                </div>
                <div className="w-32 space-y-1">
                  <Label>Valor/sessão (R$)</Label>
                  <Input
                    inputMode="decimal"
                    value={(r.priceCents / 100).toFixed(2).replace(".", ",")}
                    aria-label="Valor por sessão"
                    onChange={(e) => {
                      // Máscara de centavos: só dígitos, preenchendo da direita (1500 → 15,00).
                      const digits = e.target.value.replace(/\D/g, "").slice(0, 9);
                      patch(r.key, { priceCents: digits ? Number(digits) : 0 });
                    }}
                  />
                </div>
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  aria-label="Remover procedimento"
                  onClick={() => setRows((cur) => cur.filter((x) => x.key !== r.key))}
                >
                  <Trash2 className="h-4 w-4" />
                </Button>
              </div>
              {r.reason && <p className="text-xs text-muted-foreground">Motivo: {r.reason}</p>}
            </div>
          ))}
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() =>
              setRows((cur) => [
                ...cur,
                {
                  key: crypto.randomUUID(),
                  catalogItemId: "",
                  sessions: 1,
                  priceCents: 0,
                  reason: "",
                },
              ])
            }
          >
            <Plus className="mr-1.5 h-4 w-4" /> Adicionar procedimento
          </Button>

          <div className="flex flex-wrap items-end gap-3">
            <div className="w-48 space-y-1">
              <Label>Reavaliação</Label>
              <Select value={String(months)} onValueChange={(v) => setMonths(Number(v))}>
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {MONTHS.map((m) => (
                    <SelectItem key={m} value={String(m)}>
                      {m === 0 ? "Sem retorno" : `Em ${m} meses`}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>

          {title && (
            <p className="break-words text-sm text-muted-foreground">
              Nome do orçamento: <span className="font-medium text-foreground">{title}</span>
            </p>
          )}
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="text-sm font-medium">Total: {centsToBRL(total)}</p>
            <Button
              type="button"
              onClick={() => apply.mutate()}
              disabled={!ready || apply.isPending}
            >
              {apply.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}
              Gerar orçamento
            </Button>
          </div>
          <p className="text-xs text-muted-foreground">
            Cria os procedimentos “a realizar” (um por sessão), o orçamento em rascunho e o retorno
            da reavaliação. A aprovação e as parcelas seguem na aba Orçamentos.
          </p>
        </section>
      )}
    </div>
  );
}
