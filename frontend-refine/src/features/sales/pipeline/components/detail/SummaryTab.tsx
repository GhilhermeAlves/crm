"use client";

import { useState } from "react";
import Link from "next/link";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { DateTimePicker } from "@/components/ui/date-time-picker";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useOpportunityAssignees } from "../../hooks/useBoard";
import { useUpdateOpportunity } from "../../hooks/useDetails";
import type { OpportunityDetails } from "../../types/pipeline.types";

type Props = { companyId: string | null; details: OpportunityDetails; canEdit: boolean };

/** Dados da oportunidade. Com produtos, o valor é a soma deles. */
export function SummaryTab({ companyId, details, canEdit }: Props) {
  const { opportunity, summary, items } = details;
  const { can } = useAuthorization();
  const { data: people = [] } = useOpportunityAssignees(companyId);
  const update = useUpdateOpportunity(companyId, opportunity.id);
  const [title, setTitle] = useState(opportunity.title);
  const [value, setValue] = useState(String(opportunity.value));
  const [assignedTo, setAssignedTo] = useState(opportunity.assignedTo ?? "");
  const [closeDate, setCloseDate] = useState(opportunity.expectedCloseDate ?? "");
  const [notes, setNotes] = useState(opportunity.notes ?? "");
  // Quem saiu da empresa continua aparecendo como responsável.
  const former = !!assignedTo && !people.some((person) => person.id === assignedTo);

  return (
    <form
      className="space-y-4"
      onSubmit={(e) => {
        e.preventDefault();
        update.mutate({
          title: title.trim(),
          value: items.length > 0 ? opportunity.value : Number(value),
          assignedTo: assignedTo || undefined,
          expectedCloseDate: closeDate ? `${closeDate.slice(0, 10)}T00:00:00` : undefined,
          notes,
        });
      }}
    >
      <p className="text-sm">
        <span className="text-muted-foreground">{t("funnel.detail.contact")}: </span>
        {can("contact:read") ? (
          <Link className="underline" href={`/contacts/${opportunity.contactId}`}>
            {summary.contactName ?? t("funnel.leads.noName")}
          </Link>
        ) : (
          (summary.contactName ?? t("funnel.leads.noName"))
        )}
      </p>
      <fieldset disabled={!canEdit} className="grid gap-4 sm:grid-cols-2">
        <div className="space-y-2 sm:col-span-2">
          <Label htmlFor="detail-title">{t("funnel.leads.titleField")}</Label>
          <Input
            id="detail-title"
            required
            maxLength={200}
            value={title}
            onChange={(e) => setTitle(e.target.value)}
          />
        </div>
        <div className="space-y-2">
          <Label htmlFor="detail-value">{t("funnel.leads.valueField")}</Label>
          <Input
            id="detail-value"
            type="number"
            required
            min={0.01}
            step={0.01}
            disabled={items.length > 0}
            value={items.length > 0 ? opportunity.value : value}
            onChange={(e) => setValue(e.target.value)}
          />
          {items.length > 0 && (
            <p className="text-xs text-muted-foreground">{t("funnel.detail.valueFromItems")}</p>
          )}
        </div>
        <div className="space-y-2">
          <Label htmlFor="detail-assignee">{t("funnel.entry.assignee")}</Label>
          <select
            id="detail-assignee"
            className="h-10 w-full rounded-md border border-input bg-background px-3 text-sm"
            value={assignedTo}
            onChange={(e) => setAssignedTo(e.target.value)}
          >
            {!opportunity.assignedTo && <option value="">{t("funnel.entry.noAssignee")}</option>}
            {former && <option value={assignedTo}>{summary.assigneeName ?? "—"}</option>}
            {people.map((person) => (
              <option key={person.id} value={person.id}>
                {person.name}
              </option>
            ))}
          </select>
        </div>
        <div className="space-y-2">
          <Label>{t("funnel.detail.closeDate")}</Label>
          <DateTimePicker dateOnly value={closeDate || undefined} onChange={setCloseDate} />
        </div>
        <div className="space-y-2 sm:col-span-2">
          <Label htmlFor="detail-notes">{t("funnel.detail.notes")}</Label>
          <Textarea
            id="detail-notes"
            rows={4}
            maxLength={1000}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
          />
        </div>
      </fieldset>
      {opportunity.lossReason && (
        <p className="text-sm">
          <span className="text-muted-foreground">{t("funnel.conclude.reason")}: </span>
          {opportunity.lossReason}
        </p>
      )}
      {canEdit && (
        <div className="flex justify-end">
          <Button type="submit" disabled={update.isPending || !title.trim()}>
            {t("common.save")}
          </Button>
        </div>
      )}
    </form>
  );
}
