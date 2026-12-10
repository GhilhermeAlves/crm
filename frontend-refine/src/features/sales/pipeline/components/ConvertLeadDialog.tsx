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
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { useConvertLead } from "../hooks/useLeadEntry";
import type { NewLead } from "../types/pipeline.types";
import { leadName } from "./NewLeadsColumn";

type Props = {
  companyId: string | null;
  pipelineId: string | null;
  lead: NewLead;
  onClose: () => void;
};

/** Título e valor da oportunidade do lead. Monte só quando for abrir. */
export function ConvertLeadDialog({ companyId, pipelineId, lead, onClose }: Props) {
  const convert = useConvertLead(companyId, pipelineId);
  const [title, setTitle] = useState(leadName(lead));
  const [value, setValue] = useState("");
  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent>
        <form
          className="space-y-4"
          onSubmit={(e) => {
            e.preventDefault();
            convert.mutate(
              { leadId: lead.id, title: title.trim(), value: Number(value) },
              { onSuccess: onClose },
            );
          }}
        >
          <DialogHeader>
            <DialogTitle>{t("funnel.leads.convert")}</DialogTitle>
            <DialogDescription>{t("funnel.leads.convertText")}</DialogDescription>
          </DialogHeader>
          <div className="space-y-2">
            <Label htmlFor="convert-title">{t("funnel.leads.titleField")}</Label>
            <Input
              id="convert-title"
              required
              maxLength={200}
              value={title}
              onChange={(e) => setTitle(e.target.value)}
            />
          </div>
          <div className="space-y-2">
            <Label htmlFor="convert-value">{t("funnel.leads.valueField")}</Label>
            <Input
              id="convert-value"
              type="number"
              required
              min={0.01}
              step={0.01}
              value={value}
              onChange={(e) => setValue(e.target.value)}
            />
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" onClick={onClose}>
              {t("common.cancel")}
            </Button>
            <Button type="submit" disabled={convert.isPending || !title.trim()}>
              {t("common.save")}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
