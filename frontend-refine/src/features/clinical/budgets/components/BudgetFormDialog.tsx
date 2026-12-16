"use client";

import { useEffect, useId, useMemo, useRef, useState } from "react";
import { Pencil, Plus, Trash2 } from "lucide-react";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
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
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { ProcedureDrawer } from "@/features/clinical/procedures/components/ProcedureDrawer";
import {
  useDeleteProcedure,
  useProcedures,
} from "@/features/clinical/procedures/hooks/useProcedures";
import type { PatientProcedureResponse } from "@/features/clinical/procedures/types/procedure.types";
import { formatTeeth } from "@/features/clinical/procedures/utils/teeth";
import { useIsDentalClinic } from "@/features/identity/modules/hooks/useIsDentalClinic";
import { centsToBRL } from "@/features/finance/utils/money";
import { useCreateBudget, useUpdateBudget } from "../hooks/useBudgets";
import type { BudgetDetail } from "../types/budget.types";
import { budgetName } from "../utils/budget-name";

type Props = {
  companyId: string;
  contactId: string;
  open: boolean;
  onOpenChange: (open: boolean) => void;
  budget?: BudgetDetail | null;
  /** Procedimento já marcado ao abrir um orçamento novo (botão "Orçar" da ficha). */
  initialProcedureId?: string | null;
};

const toCents = (value: string) => Math.round(Number(value || 0) * 100);

export function BudgetFormDialog({
  companyId,
  contactId,
  open,
  onOpenChange,
  budget,
  initialProcedureId,
}: Props) {
  const uid = useId();
  const { data: procedures } = useProcedures(companyId, contactId);
  const dental = useIsDentalClinic();
  const create = useCreateBudget(companyId, contactId);
  const update = useUpdateBudget(companyId, contactId);
  const removeProcedure = useDeleteProcedure(companyId, contactId);

  // Reset só ao abrir ou trocar de orçamento: um refetch (nova referência) não apaga a edição.
  const budgetRef = useRef(budget);
  budgetRef.current = budget;
  const initialRef = useRef(initialProcedureId);
  initialRef.current = initialProcedureId;
  const budgetId = budget?.id;

  /** Nome dado à mão antes do nome automático: preservado ao editar. */
  const [customTitle, setCustomTitle] = useState<string | null>(null);
  const [notes, setNotes] = useState("");
  const [discount, setDiscount] = useState("0");
  // procedureId -> valor digitado (R$); presença da chave = item marcado.
  const [prices, setPrices] = useState<Record<string, string>>({});
  const [procedureOpen, setProcedureOpen] = useState(false);
  const [editing, setEditing] = useState<PatientProcedureResponse | null>(null);
  const [toDelete, setToDelete] = useState<PatientProcedureResponse | null>(null);

  const available = useMemo(
    () =>
      (procedures ?? []).filter(
        (p) => p.state === "PLANNED" && (p.budget == null || p.budget.id === budget?.id),
      ),
    [procedures, budget?.id],
  );

  useEffect(() => {
    if (!open) return;
    const budget = budgetRef.current;
    setCustomTitle(
      budget && budget.title !== budgetName(budget.items.map((i) => i.name)) ? budget.title : null,
    );
    setNotes(budget?.notes ?? "");
    setDiscount(String((budget?.discountCents ?? 0) / 100));
    setPrices(
      Object.fromEntries(
        (budget?.items ?? []).map((i) => [i.procedureId, String(i.priceCents / 100)]),
      ),
    );
    const initial =
      !budget && initialRef.current
        ? procedures?.find((p) => p.id === initialRef.current)
        : undefined;
    if (initial) setPrices({ [initial.id]: String(initial.priceCents / 100) });
    // eslint-disable-next-line react-hooks/exhaustive-deps -- só ao abrir
  }, [open, budgetId]);

  const toggle = (id: string, priceCents: number, checked: boolean) =>
    setPrices((prev) => {
      const next = { ...prev };
      if (checked) next[id] = String(priceCents / 100);
      else delete next[id];
      return next;
    });

  const selected = available.filter((p) => p.id in prices);
  const title = customTitle ?? budgetName(selected.map((p) => p.name));
  const subtotalCents = selected.reduce((sum, p) => sum + toCents(prices[p.id]), 0);
  const discountCents = toCents(discount);
  const discountTooHigh = discountCents > subtotalCents;
  const totalCents = subtotalCents - discountCents;
  const pending = create.isPending || update.isPending;
  const canSave =
    selected.length > 0 &&
    !discountTooHigh &&
    discountCents >= 0 &&
    selected.every((p) => toCents(prices[p.id]) >= 0) &&
    !pending;

  const openProcedure = (procedure: PatientProcedureResponse | null) => {
    setEditing(procedure);
    setProcedureOpen(true);
  };

  // No servidor, excluir o último procedimento de um rascunho apaga o orçamento.
  const emptiesBudget = (p: PatientProcedureResponse) =>
    !!budget &&
    p.budget?.id === budget.id &&
    !available.some((other) => other.id !== p.id && other.budget?.id === budget.id);

  const confirmDelete = () => {
    if (!toDelete) return;
    const closes = emptiesBudget(toDelete);
    const { id } = toDelete;
    removeProcedure.mutate(id, {
      onSuccess: () => {
        setToDelete(null);
        toggle(id, 0, false);
        if (closes) onOpenChange(false);
      },
    });
  };

  const save = () => {
    const payload = {
      title,
      procedureIds: selected.map((p) => p.id),
      discountCents,
      notes: notes.trim() || null,
      itemPrices: Object.fromEntries(selected.map((p) => [p.id, toCents(prices[p.id])])),
    };
    const options = { onSuccess: () => onOpenChange(false) };
    if (budget) update.mutate({ budgetId: budget.id, payload }, options);
    else create.mutate(payload, options);
  };

  return (
    <>
      <Dialog open={open} onOpenChange={onOpenChange}>
        <DialogContent className="max-h-[90vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>{budget ? "Editar orçamento" : "Novo orçamento"}</DialogTitle>
            <DialogDescription>Selecione os procedimentos e ajuste os valores.</DialogDescription>
          </DialogHeader>
          <div className="space-y-4">
            <h3 className="text-sm font-medium">Procedimentos</h3>
            {available.length === 0 ? (
              <p className="text-sm text-muted-foreground">
                Nenhum procedimento &quot;A realizar&quot; disponível. Inclua um novo abaixo.
              </p>
            ) : (
              <ul className="space-y-2">
                {available.map((p) => {
                  const checked = p.id in prices;
                  return (
                    <li key={p.id} className="flex flex-wrap items-center gap-x-3 gap-y-1">
                      <Checkbox
                        id={`${uid}-item-${p.id}`}
                        checked={checked}
                        onCheckedChange={(v) => toggle(p.id, p.priceCents, v === true)}
                      />
                      <Label
                        htmlFor={`${uid}-item-${p.id}`}
                        className="min-w-[45%] flex-1 break-words font-normal"
                      >
                        {dental ? `${p.name} — ${formatTeeth(p.teeth)}` : p.name}
                      </Label>
                      {checked && (
                        <Input
                          aria-label={`Valor (R$) de ${p.name}`}
                          className="w-28"
                          type="number"
                          step="0.01"
                          min="0"
                          value={prices[p.id]}
                          onChange={(e) =>
                            setPrices((prev) => ({ ...prev, [p.id]: e.target.value }))
                          }
                        />
                      )}
                      <div className="ml-auto flex">
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon"
                          aria-label={`Editar ${p.name}`}
                          onClick={() => openProcedure(p)}
                        >
                          <Pencil className="h-4 w-4" />
                        </Button>
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon"
                          className="text-destructive hover:text-destructive"
                          aria-label={`Excluir ${p.name}`}
                          onClick={() => setToDelete(p)}
                        >
                          <Trash2 className="h-4 w-4" />
                        </Button>
                      </div>
                    </li>
                  );
                })}
              </ul>
            )}

            <Button type="button" variant="outline" size="sm" onClick={() => openProcedure(null)}>
              <Plus className="mr-1 h-4 w-4" />
              Novo procedimento
            </Button>

            {title && (
              <p className="break-words text-sm text-muted-foreground">
                Nome do orçamento: <span className="font-medium text-foreground">{title}</span>
              </p>
            )}

            <div className="space-y-2">
              <Label htmlFor={`${uid}-discount`}>Desconto (R$)</Label>
              <Input
                id={`${uid}-discount`}
                type="number"
                step="0.01"
                min="0"
                value={discount}
                onChange={(e) => setDiscount(e.target.value)}
              />
              {discountTooHigh && (
                <p className="text-sm text-destructive">
                  O desconto não pode ser maior que o subtotal.
                </p>
              )}
            </div>
            <div className="space-y-2">
              <Label htmlFor={`${uid}-notes`}>Observações</Label>
              <Textarea
                id={`${uid}-notes`}
                value={notes}
                onChange={(e) => setNotes(e.target.value)}
              />
            </div>

            <dl className="space-y-1 rounded-md border p-3 text-sm tabular-nums">
              <div className="flex justify-between">
                <dt>Subtotal</dt>
                <dd data-testid="budget-subtotal">{centsToBRL(subtotalCents)}</dd>
              </div>
              <div className="flex justify-between">
                <dt>Desconto</dt>
                <dd data-testid="budget-discount">{centsToBRL(discountCents)}</dd>
              </div>
              <div className="flex justify-between font-semibold">
                <dt>Total</dt>
                <dd data-testid="budget-total">{centsToBRL(totalCents)}</dd>
              </div>
            </dl>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => onOpenChange(false)}>
              Cancelar
            </Button>
            <Button onClick={save} disabled={!canSave}>
              Salvar
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
      <ProcedureDrawer
        companyId={companyId}
        contactId={contactId}
        open={procedureOpen}
        onOpenChange={setProcedureOpen}
        showTeeth={dental}
        procedure={editing}
        onUpdated={(p) => {
          // Só troca o valor do orçamento quando o preço do procedimento mudou.
          if (p.id in prices && p.priceCents !== editing?.priceCents) {
            toggle(p.id, p.priceCents, true);
          }
        }}
        onCreated={(p) => {
          if (p.state === "PLANNED") toggle(p.id, p.priceCents, true);
        }}
      />
      <ConfirmDialog
        open={toDelete !== null}
        onOpenChange={(value) => !value && setToDelete(null)}
        title={`Excluir ${toDelete?.name ?? "procedimento"}?`}
        description={
          toDelete && emptiesBudget(toDelete)
            ? "O procedimento sai do plano do paciente. Como é o único deste orçamento, o orçamento também será excluído."
            : "O procedimento sai do plano do paciente. Para só tirar do orçamento, desmarque a caixa."
        }
        confirmLabel="Excluir"
        variant="destructive"
        isLoading={removeProcedure.isPending}
        onConfirm={confirmDelete}
      />
    </>
  );
}
