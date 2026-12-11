"use client";

import { useState, type FormEvent } from "react";
import { AlarmClockCheck } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Switch } from "@/components/ui/switch";
import { cn } from "@/lib/utils";
import { useChangeSlaPolicy, useQueues, useSlaPolicies } from "../hooks/useOmnichannel";
import type { SlaPolicy } from "../types/omnichannel.types";
import { QueueSelect } from "./inbox/QueueSelect";

const DAYS = [1, 2, 3, 4, 5, 6, 7] as const;

const NEW_POLICY: SlaPolicy = {
  queueId: null,
  enabled: false,
  firstAttentionMinutes: 5,
  firstCriticalMinutes: 15,
  resolutionAttentionMinutes: null,
  resolutionCriticalMinutes: null,
  businessHours: true,
  workStart: "08:00",
  workEnd: "18:00",
  workDays: [1, 2, 3, 4, 5],
  countWithAssistant: false,
};

/** Prazos de resposta: o padrão e os dos setores que tiverem um próprio. */
export function SlaCard({ canEdit }: { canEdit: boolean }) {
  const { data: policies, isError } = useSlaPolicies();
  const { data: queues = [] } = useQueues();
  const [queueId, setQueueId] = useState("");

  const fallback = policies?.find((p) => !p.queueId) ?? NEW_POLICY;
  const own = policies?.find((p) => (p.queueId ?? "") === queueId);
  const policy = own ?? { ...fallback, queueId: queueId || null };

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2 text-base">
          <AlarmClockCheck className="h-4 w-4" />
          {t("sla.title")}
        </CardTitle>
        <p className="text-sm text-muted-foreground">{t("sla.text")}</p>
      </CardHeader>
      <CardContent className="space-y-4">
        {!policies ? (
          <p className="text-sm text-muted-foreground">
            {t(isError ? "sla.error" : "common.loading")}
          </p>
        ) : (
          <>
            <QueueSelect
              queues={queues}
              value={queueId}
              onChange={setQueueId}
              emptyLabel={t("sla.default")}
              ariaLabel={t("sla.sector")}
            />
            {queueId && !own && (
              <p className="text-sm text-muted-foreground">{t("sla.inherits")}</p>
            )}
            <PolicyForm
              key={JSON.stringify(policy)}
              policy={policy}
              removable={!!queueId && !!own}
              canEdit={canEdit}
            />
          </>
        )}
      </CardContent>
    </Card>
  );
}

const toMinutes = (value: string) => (value.trim() ? Number(value) : null);

function validate(p: SlaPolicy): string | null {
  const targets = [
    [p.firstAttentionMinutes, p.firstCriticalMinutes],
    [p.resolutionAttentionMinutes, p.resolutionCriticalMinutes],
  ].filter(([attention, critical]) => attention !== null || critical !== null);
  if (targets.some(([a, c]) => a === null || c === null || a < 1 || a >= c))
    return t("sla.invalid");
  if (p.enabled && targets.length === 0) return t("sla.needTarget");
  if (p.workDays.length === 0) return t("sla.needDay");
  if (p.workStart >= p.workEnd) return t("sla.needHours");
  return null;
}

type FormProps = { policy: SlaPolicy; removable: boolean; canEdit: boolean };

function PolicyForm({ policy, removable, canEdit }: FormProps) {
  const change = useChangeSlaPolicy();
  const [form, setForm] = useState(policy);
  const [error, setError] = useState<string | null>(null);
  const set = (patch: Partial<SlaPolicy>) => setForm((f) => ({ ...f, ...patch }));

  const submit = (e: FormEvent) => {
    e.preventDefault();
    const problem = validate(form);
    setError(problem);
    if (!problem) change.mutate({ type: "save", policy: form });
  };

  const toggle = (
    key: "enabled" | "businessHours" | "countWithAssistant",
    label: string,
    hint?: string,
  ) => (
    <div className="flex items-start gap-3">
      <Switch
        id={`sla-${key}`}
        checked={form[key]}
        onCheckedChange={(checked) => set({ [key]: checked } as Partial<SlaPolicy>)}
      />
      <div>
        <Label htmlFor={`sla-${key}`}>{label}</Label>
        {hint && <p className="text-xs text-muted-foreground">{hint}</p>}
      </div>
    </div>
  );

  const limit = (
    key:
      | "firstAttentionMinutes"
      | "firstCriticalMinutes"
      | "resolutionAttentionMinutes"
      | "resolutionCriticalMinutes",
    target: string,
    label: string,
  ) => (
    <div className="space-y-1">
      <Label htmlFor={`sla-${key}`} className="text-xs font-normal">
        {label}
      </Label>
      <Input
        id={`sla-${key}`}
        type="number"
        min={1}
        max={129600}
        step={1}
        aria-label={`${target}: ${label}`}
        value={form[key] ?? ""}
        onChange={(e) => set({ [key]: toMinutes(e.target.value) } as Partial<SlaPolicy>)}
        className="w-32"
      />
    </div>
  );

  return (
    <form onSubmit={submit} noValidate>
      <fieldset disabled={!canEdit} className="space-y-4">
        {toggle("enabled", t("sla.active"))}
        <div className="grid gap-4 sm:grid-cols-2">
          <div className="space-y-2">
            <p className="text-sm font-medium">{t("sla.first")}</p>
            <p className="text-xs text-muted-foreground">{t("sla.firstHint")}</p>
            <div className="flex gap-3">
              {limit("firstAttentionMinutes", t("sla.first"), t("sla.attention"))}
              {limit("firstCriticalMinutes", t("sla.first"), t("sla.critical"))}
            </div>
          </div>
          <div className="space-y-2">
            <p className="text-sm font-medium">{t("sla.resolution")}</p>
            <p className="text-xs text-muted-foreground">{t("sla.resolutionHint")}</p>
            <div className="flex gap-3">
              {limit("resolutionAttentionMinutes", t("sla.resolution"), t("sla.attention"))}
              {limit("resolutionCriticalMinutes", t("sla.resolution"), t("sla.critical"))}
            </div>
          </div>
        </div>
        {toggle("businessHours", t("sla.businessHours"), t("sla.businessHoursHint"))}
        {form.businessHours && (
          <div className="flex flex-wrap items-end gap-3">
            <div role="group" aria-label={t("sla.days")} className="flex flex-wrap gap-1">
              {DAYS.map((day) => {
                const on = form.workDays.includes(day);
                return (
                  <Button
                    key={day}
                    type="button"
                    size="sm"
                    variant={on ? "default" : "outline"}
                    aria-pressed={on}
                    className={cn("h-9 px-2.5", !on && "text-muted-foreground")}
                    onClick={() =>
                      set({
                        workDays: on
                          ? form.workDays.filter((d) => d !== day)
                          : [...form.workDays, day].sort(),
                      })
                    }
                  >
                    {t(`sla.day.${day}`)}
                  </Button>
                );
              })}
            </div>
            <Input
              type="time"
              aria-label={t("sla.workStart")}
              value={form.workStart}
              onChange={(e) => set({ workStart: e.target.value })}
              className="w-28"
            />
            <Input
              type="time"
              aria-label={t("sla.workEnd")}
              value={form.workEnd}
              onChange={(e) => set({ workEnd: e.target.value })}
              className="w-28"
            />
          </div>
        )}
        {toggle("countWithAssistant", t("sla.countAssistant"))}
        {error && (
          <p role="alert" className="text-sm text-destructive">
            {error}
          </p>
        )}
        {canEdit && (
          <div className="flex gap-2">
            <Button type="submit" disabled={change.isPending}>
              {t("common.save")}
            </Button>
            {removable && (
              <Button
                type="button"
                variant="outline"
                disabled={change.isPending}
                onClick={() => change.mutate({ type: "delete", queueId: policy.queueId! })}
              >
                {t("sla.useDefault")}
              </Button>
            )}
          </div>
        )}
      </fieldset>
    </form>
  );
}
