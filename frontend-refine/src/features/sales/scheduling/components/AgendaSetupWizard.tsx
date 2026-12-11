"use client";

import { useState } from "react";
import { CalendarCog } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { useMembers } from "@/features/identity/members/hooks/useMembers";
import { useAgendaSetup, useAppointmentTypes } from "../hooks/useScheduling";
import { useSchedulingPermissions } from "../schemas/scheduling.schema";
import type { AgendaStatus } from "../services/scheduling.service";

const STEPS = [
  t("agenda.setup.step.people"),
  t("agenda.setup.step.type"),
  t("agenda.setup.step.hours"),
];
const MISSING_LABELS = {
  PROFESSIONALS: STEPS[0],
  TYPES: STEPS[1],
  HOURS: STEPS[2],
};
const WEEKDAYS = ["Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"];

/** Aparece no lugar do calendário enquanto a empresa não tem como oferecer horários. */
export function AgendaNotReady({
  companyId,
  status,
  onSkip,
}: {
  companyId: string | null;
  status: AgendaStatus;
  onSkip: () => void;
}) {
  const { canConfigure } = useSchedulingPermissions();
  const [open, setOpen] = useState(false);

  return (
    <div className="flex min-h-[60vh] flex-col items-center justify-center gap-4 text-center">
      <CalendarCog className="h-10 w-10 text-muted-foreground" aria-hidden />
      <h1 className="text-xl font-semibold">{t("agenda.setup.title")}</h1>
      <p className="max-w-md text-sm text-muted-foreground">
        {canConfigure ? t("agenda.setup.intro") : t("agenda.setup.askManager")}
      </p>
      {canConfigure && (
        <p className="text-sm">
          {t("agenda.setup.missing", {
            items: status.missing.map((item) => MISSING_LABELS[item]).join(", "),
          })}
        </p>
      )}
      <div className="flex flex-wrap justify-center gap-2">
        {canConfigure && <Button onClick={() => setOpen(true)}>{t("agenda.setup.start")}</Button>}
        <Button variant="outline" onClick={onSkip}>
          {t("agenda.setup.skip")}
        </Button>
      </div>
      {open && <AgendaSetupWizard companyId={companyId} onClose={() => setOpen(false)} />}
    </div>
  );
}

const toggle = <V,>(list: V[], value: V): V[] =>
  list.includes(value) ? list.filter((item) => item !== value) : [...list, value];

/** Quem atende → O que se marca → Horários. Só grava no fim, tudo de uma vez. */
export function AgendaSetupWizard({
  companyId,
  onClose,
}: {
  companyId: string | null;
  onClose: () => void;
}) {
  const { data: members = [] } = useMembers(companyId);
  const { data: types = [] } = useAppointmentTypes(companyId);
  const setup = useAgendaSetup(companyId);

  const [step, setStep] = useState(0);
  const [hostIds, setHostIds] = useState<string[]>([]);
  // Vazio no estado = ainda não mexeu: vale o primeiro tipo já cadastrado.
  const [typedName, setTypedName] = useState<string | null>(null);
  const [typedDuration, setTypedDuration] = useState<string | null>(null);
  const [weekdays, setWeekdays] = useState([1, 2, 3, 4, 5]);
  const [start, setStart] = useState("08:00");
  const [end, setEnd] = useState("18:00");
  const [hasBreak, setHasBreak] = useState(true);
  const [breakStart, setBreakStart] = useState("12:00");
  const [breakEnd, setBreakEnd] = useState("13:00");

  const typeName = typedName ?? types[0]?.name ?? t("agenda.setup.defaultType");
  const duration = typedDuration ?? String(types[0]?.durationMinutes ?? 30);
  const minutes = Number(duration);

  const hoursValid =
    weekdays.length > 0 &&
    !!start &&
    start < end &&
    (!hasBreak || (start < breakStart && breakStart < breakEnd && breakEnd < end));
  const valid = [
    hostIds.length > 0,
    typeName.trim().length > 0 && Number.isInteger(minutes) && minutes >= 5 && minutes <= 480,
    hoursValid,
  ][step];

  const finish = () =>
    setup.mutate(
      {
        hostIds,
        typeName: typeName.trim(),
        durationMinutes: minutes,
        weekdays,
        periods: hasBreak
          ? [
              { start, end: breakStart },
              { start: breakEnd, end },
            ]
          : [{ start, end }],
      },
      { onSuccess: onClose },
    );

  const timeInput = (label: string, value: string, onChange: (value: string) => void) => (
    <Label className="space-y-1 text-sm">
      <span>{label}</span>
      <Input type="time" value={value} onChange={(e) => onChange(e.target.value)} />
    </Label>
  );

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent aria-describedby={undefined}>
        <DialogHeader>
          <DialogTitle>{STEPS[step]}</DialogTitle>
          <p className="text-xs text-muted-foreground">
            {t("agenda.setup.progress", { n: step + 1, total: STEPS.length })}
          </p>
        </DialogHeader>

        {step === 0 && (
          <div className="space-y-2">
            <p className="text-sm text-muted-foreground">{t("agenda.setup.peopleHint")}</p>
            <div className="max-h-64 space-y-1 overflow-y-auto">
              {members
                .filter((member) => member.status === "ACTIVE")
                .map((member) => (
                  <label
                    key={member.userId}
                    className="flex items-center gap-2 rounded-md px-2 py-1.5 text-sm hover:bg-muted"
                  >
                    <input
                      type="checkbox"
                      checked={hostIds.includes(member.userId)}
                      onChange={() => setHostIds((ids) => toggle(ids, member.userId))}
                    />
                    {member.name || member.email}
                  </label>
                ))}
            </div>
          </div>
        )}

        {step === 1 && (
          <div className="space-y-4">
            <div className="space-y-2">
              <Label htmlFor="setup-type">{t("agenda.setup.typeName")}</Label>
              <Input
                id="setup-type"
                list="setup-types"
                maxLength={120}
                value={typeName}
                onChange={(e) => setTypedName(e.target.value)}
              />
              <datalist id="setup-types">
                {types.map((type) => (
                  <option key={type.id} value={type.name} />
                ))}
              </datalist>
            </div>
            <div className="space-y-2">
              <Label htmlFor="setup-duration">{t("agenda.setup.duration")}</Label>
              <Input
                id="setup-duration"
                type="number"
                min={5}
                max={480}
                step={5}
                value={duration}
                onChange={(e) => setTypedDuration(e.target.value)}
              />
            </div>
          </div>
        )}

        {step === 2 && (
          <div className="space-y-4">
            <div className="flex flex-wrap gap-1.5">
              {WEEKDAYS.map((label, index) => {
                const selected = weekdays.includes(index + 1);
                return (
                  <Button
                    key={label}
                    type="button"
                    size="sm"
                    variant={selected ? "default" : "outline"}
                    aria-pressed={selected}
                    onClick={() => setWeekdays((days) => toggle(days, index + 1))}
                  >
                    {label}
                  </Button>
                );
              })}
            </div>
            <div className="grid grid-cols-2 gap-3">
              {timeInput(t("agenda.setup.from"), start, setStart)}
              {timeInput(t("agenda.setup.to"), end, setEnd)}
            </div>
            <label className="flex items-center gap-2 text-sm">
              <input
                type="checkbox"
                checked={hasBreak}
                onChange={(e) => setHasBreak(e.target.checked)}
              />
              {t("agenda.setup.break")}
            </label>
            {hasBreak && (
              <div className="grid grid-cols-2 gap-3">
                {timeInput(t("agenda.setup.breakFrom"), breakStart, setBreakStart)}
                {timeInput(t("agenda.setup.breakTo"), breakEnd, setBreakEnd)}
              </div>
            )}
            {!hoursValid && (
              <p role="alert" className="text-sm text-destructive">
                {t("agenda.setup.invalidHours")}
              </p>
            )}
            <p className="text-xs text-muted-foreground">{t("agenda.setup.hoursHint")}</p>
          </div>
        )}

        <div className="flex justify-between gap-2">
          <Button variant="outline" onClick={() => (step === 0 ? onClose() : setStep(step - 1))}>
            {step === 0 ? t("common.cancel") : t("agenda.setup.back")}
          </Button>
          {step < STEPS.length - 1 ? (
            <Button disabled={!valid} onClick={() => setStep(step + 1)}>
              {t("agenda.setup.next")}
            </Button>
          ) : (
            <Button disabled={!valid || setup.isPending} onClick={finish}>
              {t("agenda.setup.finish")}
            </Button>
          )}
        </div>
      </DialogContent>
    </Dialog>
  );
}
