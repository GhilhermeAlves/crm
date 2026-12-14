"use client";

import { useEffect, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowDown, ArrowUp, Plus, Trash2 } from "lucide-react";
import { toast } from "sonner";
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
import { Label } from "@/components/ui/label";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";

type Step = { delayMinutes: number; message: string };
type Unit = "minutes" | "hours" | "days";
type Row = { amount: string; unit: Unit; message: string };

const FACTOR: Record<Unit, number> = { minutes: 1, hours: 60, days: 1440 };
const MAX_STEPS = 20;

function toRow(step: Step): Row {
  const unit: Unit =
    step.delayMinutes > 0 && step.delayMinutes % 1440 === 0
      ? "days"
      : step.delayMinutes > 0 && step.delayMinutes % 60 === 0
        ? "hours"
        : "minutes";
  return { amount: String(step.delayMinutes / FACTOR[unit]), unit, message: step.message };
}

const url = (id: string) => `/omnichannel/follow-up-sequences/${id}/steps`;

type Props = { sequenceId: string | null; sequenceName?: string; onClose: () => void };

/** Passos da sequência: espera (desde o passo anterior) e mensagem de cada envio. */
export function FollowUpStepsDialog({ sequenceId, sequenceName, onClose }: Props) {
  const queryClient = useQueryClient();
  const steps = useQuery({
    queryKey: ["follow-up-sequence-steps", sequenceId],
    queryFn: async () => (await api.get<Step[]>(url(sequenceId as string))).data,
    enabled: !!sequenceId,
    gcTime: 0,
  });
  const [rows, setRows] = useState<Row[]>([]);
  useEffect(() => {
    if (steps.data) setRows(steps.data.map(toRow));
  }, [steps.data]);

  const save = useMutation({
    mutationFn: async (body: Step[]) =>
      (await api.put<Step[]>(url(sequenceId as string), body)).data,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["follow-up-sequence-steps", sequenceId] });
      toast.success("Passos salvos.");
      onClose();
    },
    onError: (e: Error) => toast.error(e.message || "Não foi possível salvar os passos."),
  });

  const update = (i: number, change: Partial<Row>) =>
    setRows(rows.map((r, idx) => (idx === i ? { ...r, ...change } : r)));
  const swap = (i: number, j: number) => {
    const next = [...rows];
    [next[i], next[j]] = [next[j], next[i]];
    setRows(next);
  };
  const invalid = rows.some((r) => !r.message.trim() || !(Number(r.amount) >= 0));

  const submit = () =>
    save.mutate(
      rows.map((r) => ({
        delayMinutes: Math.round(Number(r.amount) * FACTOR[r.unit]),
        message: r.message.trim(),
      })),
    );

  return (
    <Dialog open={!!sequenceId} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-2xl">
        <DialogHeader>
          <DialogTitle>Passos{sequenceName ? ` — ${sequenceName}` : ""}</DialogTitle>
          <DialogDescription>
            Cada passo espera o tempo indicado depois do anterior (o primeiro conta a partir de
            quando a sequência é aplicada na conversa).
          </DialogDescription>
        </DialogHeader>

        {steps.isLoading ? (
          <Skeleton className="h-40 w-full" />
        ) : (
          <div className="max-h-[60vh] space-y-3 overflow-y-auto pr-1">
            {rows.length === 0 && (
              <p className="py-6 text-center text-sm text-muted-foreground">
                Nenhum passo ainda. Adicione o primeiro.
              </p>
            )}
            {rows.map((row, i) => (
              <div key={i} className="space-y-2 rounded-md border p-3">
                <div className="flex flex-wrap items-end gap-2">
                  <span className="text-sm font-medium">Passo {i + 1}</span>
                  <div className="ml-auto flex items-end gap-2">
                    <div className="space-y-1">
                      <Label htmlFor={`delay-${i}`} className="text-xs">
                        Esperar
                      </Label>
                      <Input
                        id={`delay-${i}`}
                        type="number"
                        min={0}
                        className="w-24"
                        value={row.amount}
                        onChange={(e) => update(i, { amount: e.target.value })}
                      />
                    </div>
                    <Select value={row.unit} onValueChange={(v) => update(i, { unit: v as Unit })}>
                      <SelectTrigger className="w-28" aria-label="Unidade">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="minutes">minutos</SelectItem>
                        <SelectItem value="hours">horas</SelectItem>
                        <SelectItem value="days">dias</SelectItem>
                      </SelectContent>
                    </Select>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon"
                      aria-label="Subir passo"
                      disabled={i === 0}
                      onClick={() => swap(i, i - 1)}
                    >
                      <ArrowUp className="h-4 w-4" />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon"
                      aria-label="Descer passo"
                      disabled={i === rows.length - 1}
                      onClick={() => swap(i, i + 1)}
                    >
                      <ArrowDown className="h-4 w-4" />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon"
                      aria-label="Excluir passo"
                      onClick={() => setRows(rows.filter((_, idx) => idx !== i))}
                    >
                      <Trash2 className="h-4 w-4" />
                    </Button>
                  </div>
                </div>
                <Textarea
                  rows={3}
                  placeholder="Mensagem enviada ao paciente"
                  value={row.message}
                  onChange={(e) => update(i, { message: e.target.value })}
                />
              </div>
            ))}
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={rows.length >= MAX_STEPS}
              onClick={() => setRows([...rows, { amount: "1", unit: "days", message: "" }])}
            >
              <Plus className="mr-2 h-4 w-4" />
              Adicionar passo
            </Button>
          </div>
        )}

        <DialogFooter>
          <Button variant="outline" onClick={onClose}>
            Cancelar
          </Button>
          <Button onClick={submit} disabled={invalid || save.isPending || steps.isLoading}>
            Salvar passos
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
