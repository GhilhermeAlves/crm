"use client";

import { useState } from "react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { useConcludeOpportunity, useOpportunityReasons } from "../hooks/useOpportunities";
import type { ReasonKind } from "../types/pipeline.types";

type Props = {
  companyId: string | null;
  opportunity: { id: string; title: string };
  kind: ReasonKind;
  onClose: () => void;
};

/** Ganhar (motivo opcional) ou perder (motivo obrigatório). Monte só quando for abrir. */
export function ConcludeDialog({ companyId, opportunity, kind, onClose }: Props) {
  const { data: reasons = [] } = useOpportunityReasons(companyId, kind);
  const conclude = useConcludeOpportunity(companyId);
  const [reasonId, setReasonId] = useState("");
  const [note, setNote] = useState("");
  const won = kind === "WON";
  const missing = !won && !reasonId && !note.trim();

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t(won ? "funnel.card.win" : "funnel.card.lose")}</DialogTitle>
          <DialogDescription>{opportunity.title}</DialogDescription>
        </DialogHeader>
        <div className="space-y-2">
          <Label htmlFor="conclude-reason">
            {t(won ? "funnel.conclude.reasonOptional" : "funnel.conclude.reason")}
          </Label>
          <select
            id="conclude-reason"
            className="h-10 w-full rounded-md border border-input bg-background px-3 text-sm"
            value={reasonId}
            onChange={(e) => setReasonId(e.target.value)}
          >
            <option value="">{t("funnel.conclude.choose")}</option>
            {reasons.map((reason) => (
              <option key={reason.id} value={reason.id}>
                {reason.name}
              </option>
            ))}
          </select>
        </div>
        <div className="space-y-2">
          <Label htmlFor="conclude-note">{t("funnel.conclude.note")}</Label>
          <Textarea
            id="conclude-note"
            rows={3}
            maxLength={400}
            value={note}
            onChange={(e) => setNote(e.target.value)}
          />
        </div>
        <DialogFooter>
          <Button variant="outline" onClick={onClose}>
            {t("common.cancel")}
          </Button>
          <Button
            variant={won ? "default" : "destructive"}
            disabled={missing || conclude.isPending}
            onClick={() =>
              conclude.mutate(
                {
                  kind,
                  id: opportunity.id,
                  reasonId: reasonId || undefined,
                  note: note.trim() || undefined,
                },
                { onSuccess: onClose },
              )
            }
          >
            {t(won ? "funnel.conclude.confirmWon" : "funnel.conclude.confirmLost")}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
