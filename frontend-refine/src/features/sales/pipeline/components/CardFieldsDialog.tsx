"use client";

import { useState } from "react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Switch } from "@/components/ui/switch";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { CARD_FIELDS, type CardFields } from "../utils/cardFields";

type Props = {
  initial: CardFields;
  onSave: (fields: CardFields) => void;
  onClose: () => void;
};

/** Liga e desliga o que aparece no cartão do negócio. */
export function CardFieldsDialog({ initial, onSave, onClose }: Props) {
  const [fields, setFields] = useState(initial);
  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-sm">
        <DialogHeader>
          <DialogTitle>{t("funnel.cardFields.title")}</DialogTitle>
          <DialogDescription>{t("funnel.cardFields.hint")}</DialogDescription>
        </DialogHeader>
        <ul className="space-y-2">
          {CARD_FIELDS.map((field) => (
            <li key={field} className="flex items-center justify-between gap-2 text-sm">
              <label htmlFor={`card-field-${field}`}>{t(`funnel.cardFields.${field}`)}</label>
              <Switch
                id={`card-field-${field}`}
                checked={fields[field]}
                onCheckedChange={(on) => setFields({ ...fields, [field]: on })}
              />
            </li>
          ))}
        </ul>
        <DialogFooter>
          <Button variant="outline" onClick={onClose}>
            {t("common.cancel")}
          </Button>
          <Button onClick={() => onSave(fields)}>{t("common.save")}</Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
