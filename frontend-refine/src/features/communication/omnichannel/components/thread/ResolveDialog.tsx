import { useState, type FormEvent } from "react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { useCloseReasons } from "../../hooks/useOmnichannel";
import type { ResolveRequest } from "../../types/omnichannel.types";

type Props = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  isSubmitting: boolean;
  onSubmit: (request: ResolveRequest) => void;
};

/** Finalizar com motivo e observação, os dois opcionais. */
export function ResolveDialog({ open, onOpenChange, isSubmitting, onSubmit }: Props) {
  const { data: reasons = [] } = useCloseReasons(open);
  const [reasonId, setReasonId] = useState("");
  const [note, setNote] = useState("");

  const handleOpenChange = (next: boolean) => {
    if (!next) {
      setReasonId("");
      setNote("");
    }
    onOpenChange(next);
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    onSubmit({
      ...(reasonId ? { closeReasonId: reasonId } : {}),
      ...(note.trim() ? { note: note.trim() } : {}),
    });
  };

  return (
    <Dialog open={open} onOpenChange={handleOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t("resolve.title")}</DialogTitle>
          <DialogDescription>{t("resolve.text")}</DialogDescription>
        </DialogHeader>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="space-y-1.5">
            <Label htmlFor="resolve-reason">{t("resolve.reason")}</Label>
            <select
              id="resolve-reason"
              value={reasonId}
              onChange={(e) => setReasonId(e.target.value)}
              className="h-9 w-full rounded-md border border-input bg-background px-3 text-sm"
            >
              <option value="">{t("resolve.noReason")}</option>
              {reasons.map((r) => (
                <option key={r.id} value={r.id}>
                  {r.name}
                </option>
              ))}
            </select>
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="resolve-note">{t("resolve.note")}</Label>
            <Textarea
              id="resolve-note"
              value={note}
              maxLength={500}
              rows={3}
              onChange={(e) => setNote(e.target.value)}
            />
          </div>
          <div className="flex justify-end gap-2">
            <Button type="button" variant="outline" onClick={() => handleOpenChange(false)}>
              {t("common.cancel")}
            </Button>
            <Button type="submit" disabled={isSubmitting}>
              {t("resolve.submit")}
            </Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  );
}
