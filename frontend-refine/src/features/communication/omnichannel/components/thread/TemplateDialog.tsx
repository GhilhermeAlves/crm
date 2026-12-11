"use client";

import { useState } from "react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { useApprovedTemplates, useSendTemplate } from "../../hooks/useTemplates";
import type { TemplateChoice } from "../../types/omnichannel.types";
import { isChoiceReady } from "../../utils/templates";
import { TemplatePicker } from "../TemplatePicker";

type Props = {
  conversationId: string;
  channelId: string;
  customerName: string;
  onClose: () => void;
};

/** Envia um modelo aprovado na conversa aberta. Monte só quando for abrir. */
export function TemplateDialog({ conversationId, channelId, customerName, onClose }: Props) {
  const [choice, setChoice] = useState<TemplateChoice | null>(null);
  const { data: templates = [] } = useApprovedTemplates(channelId);
  const send = useSendTemplate(conversationId);
  const ready = isChoiceReady(templates, choice);

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent aria-describedby={undefined}>
        <DialogHeader>
          <DialogTitle>{t("template.send")}</DialogTitle>
        </DialogHeader>
        <TemplatePicker
          channelId={channelId}
          value={choice}
          onChange={setChoice}
          customerName={customerName}
        />
        <div className="flex justify-end gap-2">
          <Button type="button" variant="outline" onClick={onClose}>
            {t("common.cancel")}
          </Button>
          <Button
            type="button"
            disabled={!ready || send.isPending}
            onClick={() => ready && send.mutate(choice, { onSuccess: onClose })}
          >
            {t("conv.send")}
          </Button>
        </div>
      </DialogContent>
    </Dialog>
  );
}
