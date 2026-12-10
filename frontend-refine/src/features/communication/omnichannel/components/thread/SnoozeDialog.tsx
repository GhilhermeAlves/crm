"use client";

import { useState, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { toServerDateTime } from "../../utils/messageDates";
import { snoozePresets } from "../../utils/snooze";

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  isSubmitting: boolean;
  /** Recebe a data no formato do servidor (horário de Brasília). */
  onSubmit: (until: string) => void;
};

export function SnoozeDialog({ open, onOpenChange, isSubmitting, onSubmit }: Props) {
  const [value, setValue] = useState("");
  const [error, setError] = useState("");

  const reset = () => {
    setValue("");
    setError("");
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const until = new Date(value);
    if (!value || Number.isNaN(until.getTime())) {
      setError("Informe a data e a hora.");
      return;
    }
    if (until.getTime() <= Date.now()) {
      setError("Escolha um horário no futuro.");
      return;
    }
    onSubmit(toServerDateTime(until));
  };

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        if (!next) reset();
        onOpenChange(next);
      }}
    >
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Adiar conversa</DialogTitle>
          <DialogDescription>
            A conversa fica em Adiadas, sem dono e sem a IA. No horário marcado, ou se o contato
            escrever antes, ela volta para Pendentes.
          </DialogDescription>
        </DialogHeader>
        <div className="flex flex-wrap gap-2">
          {open &&
            snoozePresets().map((preset) => (
              <Button
                key={preset.label}
                type="button"
                variant="outline"
                size="sm"
                disabled={isSubmitting}
                onClick={() => onSubmit(toServerDateTime(preset.until))}
              >
                {preset.label}
              </Button>
            ))}
        </div>
        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          <div className="space-y-1.5">
            <Label htmlFor="snooze-until">Outra data e hora</Label>
            <Input
              id="snooze-until"
              type="datetime-local"
              value={value}
              aria-invalid={!!error}
              aria-describedby={error ? "snooze-error" : undefined}
              onChange={(e) => {
                setValue(e.target.value);
                setError("");
              }}
            />
            {error && (
              <p id="snooze-error" role="alert" className="text-sm text-destructive">
                {error}
              </p>
            )}
          </div>
          <div className="flex justify-end gap-2">
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Cancelar
            </Button>
            <Button type="submit" disabled={isSubmitting}>
              {isSubmitting ? "Adiando…" : "Adiar"}
            </Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  );
}
