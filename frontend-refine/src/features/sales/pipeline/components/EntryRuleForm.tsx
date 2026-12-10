"use client";

import { useState } from "react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Skeleton } from "@/components/ui/skeleton";
import { Switch } from "@/components/ui/switch";
import { useOpportunityAssignees } from "../hooks/useBoard";
import { useEntryRule, useSaveEntryRule } from "../hooks/useLeadEntry";
import type { EntryRule, EntryRuleResponse } from "../types/pipeline.types";

type Props = { companyId: string; pipelineId: string };

const SELECT = "h-10 w-full rounded-md border border-input bg-background px-3 text-sm";

/** Entrada automática de quem escreve para a empresa. */
export function EntryRuleForm({ companyId, pipelineId }: Props) {
  const { data, isError } = useEntryRule(companyId, pipelineId);
  if (isError) {
    return (
      <p role="alert" className="text-sm text-destructive">
        {t("funnel.entry.loadError")}
      </p>
    );
  }
  if (!data) return <Skeleton className="h-48 w-full" />;
  return <Form companyId={companyId} pipelineId={pipelineId} initial={data} />;
}

function Form({ companyId, pipelineId, initial }: Props & { initial: EntryRuleResponse }) {
  const [rule, setRule] = useState(initial.rule);
  const { data: people = [] } = useOpportunityAssignees(companyId);
  const save = useSaveEntryRule(companyId, pipelineId);
  const set = (change: Partial<EntryRule>) => setRule({ ...rule, ...change });
  const direct = rule.target === "OPPORTUNITY";

  return (
    <form
      className="space-y-4"
      onSubmit={(e) => {
        e.preventDefault();
        save.mutate(rule);
      }}
    >
      <div className="flex items-center gap-3">
        <Switch
          id="entry-enabled"
          checked={rule.enabled}
          onCheckedChange={(enabled) => set({ enabled })}
        />
        <Label htmlFor="entry-enabled">{t("funnel.entry.enabled")}</Label>
      </div>
      <p className="text-sm text-muted-foreground">{t("funnel.entry.hint")}</p>

      <div className="grid gap-4 sm:grid-cols-2">
        <div className="space-y-2">
          <Label htmlFor="entry-target">{t("funnel.entry.target")}</Label>
          <select
            id="entry-target"
            className={SELECT}
            value={rule.target}
            onChange={(e) => set({ target: e.target.value as EntryRule["target"] })}
          >
            <option value="LEAD">{t("funnel.entry.targetLead")}</option>
            <option value="OPPORTUNITY">{t("funnel.entry.targetCard")}</option>
          </select>
        </div>
        {direct && (
          <div className="space-y-2">
            <Label htmlFor="entry-value">{t("funnel.entry.value")}</Label>
            <Input
              id="entry-value"
              type="number"
              required
              min={0.01}
              step={0.01}
              value={rule.defaultValue ?? ""}
              onChange={(e) =>
                set({ defaultValue: e.target.value === "" ? null : Number(e.target.value) })
              }
            />
          </div>
        )}
        <div className="space-y-2">
          <Label htmlFor="entry-assignee">{t("funnel.entry.assignee")}</Label>
          <select
            id="entry-assignee"
            className={SELECT}
            value={rule.assignedTo ?? ""}
            onChange={(e) => set({ assignedTo: e.target.value || null })}
          >
            <option value="">{t("funnel.entry.noAssignee")}</option>
            {people.map((person) => (
              <option key={person.id} value={person.id}>
                {person.name}
              </option>
            ))}
          </select>
        </div>
      </div>

      <div className="flex items-center gap-2">
        <Checkbox
          id="entry-only-new"
          checked={rule.onlyNew}
          onCheckedChange={(checked) => set({ onlyNew: checked === true })}
        />
        <Label htmlFor="entry-only-new">{t("funnel.entry.onlyNew")}</Label>
      </div>
      {!rule.onlyNew && direct && (
        <div className="space-y-2">
          <Label htmlFor="entry-repeat">{t("funnel.entry.repeatDays")}</Label>
          <Input
            id="entry-repeat"
            type="number"
            required
            min={0}
            max={365}
            className="w-28"
            value={Number.isNaN(rule.repeatDays) ? "" : rule.repeatDays}
            onChange={(e) => set({ repeatDays: e.target.valueAsNumber })}
          />
        </div>
      )}

      {initial.channels.length > 0 && (
        <fieldset className="space-y-2">
          <legend className="text-sm font-medium">{t("funnel.entry.channels")}</legend>
          {initial.channels.map((channel) => (
            <div key={channel.id} className="flex items-center gap-2">
              <Checkbox
                id={`entry-channel-${channel.id}`}
                checked={rule.channelIds.includes(channel.id)}
                onCheckedChange={(checked) =>
                  set({
                    channelIds:
                      checked === true
                        ? [...rule.channelIds, channel.id]
                        : rule.channelIds.filter((id) => id !== channel.id),
                  })
                }
              />
              <Label htmlFor={`entry-channel-${channel.id}`}>{channel.name}</Label>
            </div>
          ))}
        </fieldset>
      )}

      <div className="flex justify-end">
        <Button type="submit" disabled={save.isPending}>
          {t("common.save")}
        </Button>
      </div>
    </form>
  );
}
