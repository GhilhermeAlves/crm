"use client";

import { useId } from "react";
import { t } from "@/i18n";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { useApprovedTemplates } from "../hooks/useTemplates";
import type { TemplateChoice } from "../types/omnichannel.types";
import { previewTemplate } from "../utils/templates";

type Props = {
  channelId: string;
  value: TemplateChoice | null;
  onChange: (choice: TemplateChoice | null) => void;
  /** Preenche o primeiro campo, que quase sempre é o nome. */
  customerName?: string;
};

/** Escolhe um modelo aprovado, preenche os campos e mostra como fica. */
export function TemplatePicker({ channelId, value, onChange, customerName }: Props) {
  const id = useId();
  const { data: templates, isError } = useApprovedTemplates(channelId);
  const selected = templates?.find((item) => item.id === value?.templateId);

  if (!templates || templates.length === 0) {
    return (
      <p role="status" className="text-sm text-muted-foreground">
        {t(isError ? "template.error" : templates ? "template.empty" : "common.loading")}
      </p>
    );
  }

  const choose = (templateId: string) => {
    const next = templates.find((item) => item.id === templateId);
    onChange(
      next
        ? {
            templateId,
            values: next.variables.map((_, i) => (i === 0 ? (customerName ?? "") : "")),
          }
        : null,
    );
  };

  return (
    <div className="space-y-3">
      <div className="space-y-2">
        <Label htmlFor={`${id}-template`}>{t("template.label")}</Label>
        <select
          id={`${id}-template`}
          className="h-10 w-full rounded-md border border-input bg-background px-3 text-sm"
          value={value?.templateId ?? ""}
          onChange={(e) => choose(e.target.value)}
        >
          <option value="">{t("template.choose")}</option>
          {templates.map((item) => (
            <option key={item.id} value={item.id}>
              {item.name} ({item.language})
            </option>
          ))}
        </select>
      </div>
      {selected && value && (
        <>
          {selected.variables.map((name, i) => (
            <div key={name} className="space-y-2">
              <Label htmlFor={`${id}-${name}`}>{t("template.field", { name })}</Label>
              <Input
                id={`${id}-${name}`}
                maxLength={500}
                value={value.values[i] ?? ""}
                onChange={(e) =>
                  onChange({
                    ...value,
                    values: value.values.map((v, j) => (j === i ? e.target.value : v)),
                  })
                }
              />
            </div>
          ))}
          <div className="rounded-md bg-muted p-3">
            <p className="mb-1 text-xs text-muted-foreground">{t("template.preview")}</p>
            <p className="whitespace-pre-wrap break-words text-sm">
              {previewTemplate(selected, value.values)}
            </p>
          </div>
        </>
      )}
    </div>
  );
}
