"use client";

import { t } from "@/i18n";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { OpportunityTimeline } from "./OpportunityTimeline";

type Props = {
  companyId: string | null;
  opportunity: { id: string; title: string };
  onClose: () => void;
};

export function OpportunityHistoryDialog({ companyId, opportunity, onClose }: Props) {
  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-h-[85vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle>{t("funnel.history.title")}</DialogTitle>
          <DialogDescription>{opportunity.title}</DialogDescription>
        </DialogHeader>
        <OpportunityTimeline companyId={companyId} id={opportunity.id} />
      </DialogContent>
    </Dialog>
  );
}
