"use client";

import { t } from "@/i18n";
import { useState, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Label } from "@/components/ui/label";
import { DateInput } from "@/components/ui/date-input";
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
      setError(t("snooze.required"));
      return;
    }
    if (until.getTime() <= Date.now()) {
      setError(t("snooze.future"));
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
          <DialogTitle>{t("snooze.title")}</DialogTitle>
          <DialogDescription>{t("snooze.text")}</DialogDescription>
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
            <Label htmlFor="snooze-until">{t("snooze.other")}</Label>
            <DateInput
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
              {t("common.cancel")}
            </Button>
            <Button type="submit" disabled={isSubmitting}>
              {isSubmitting ? t("snooze.saving") : t("conv.status.snooze")}
            </Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  );
}
