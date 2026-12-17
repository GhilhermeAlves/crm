import { useState, type FormEvent } from "react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { DateInput } from "@/components/ui/date-input";
import type {
  ScheduleHolidayRule,
  ScheduleMessageRequest,
  ScheduleRecurrence,
} from "../../types/omnichannel.types";
import { toServerDateTime } from "../../utils/messageDates";
import { RECURRENCE_LABELS } from "../../utils/schedule";

type Props = {
  onClose: () => void;
  initialBody: string;
  /** O canal tem janela de 24h. */
  hasWindow: boolean;
  isSubmitting: boolean;
  onSubmit: (request: ScheduleMessageRequest) => void;
};

const SELECT_CLASS = "h-9 w-full rounded-md border border-input bg-background px-2 text-sm";

/** Monte só quando for abrir: o texto começa com o que está no campo de mensagem. */
export function ScheduleDialog({ onClose, initialBody, hasWindow, isSubmitting, onSubmit }: Props) {
  const [body, setBody] = useState(initialBody);
  const [at, setAt] = useState("");
  const [recurrence, setRecurrence] = useState<ScheduleRecurrence>("ONCE");
  const [holidayRule, setHolidayRule] = useState<ScheduleHolidayRule>("SEND");
  const [error, setError] = useState("");

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const date = new Date(at);
    if (!body.trim()) return setError(t("schedule.needBody"));
    if (!at || !(date.getTime() > Date.now())) return setError(t("schedule.future"));
    setError("");
    onSubmit({ body: body.trim(), at: toServerDateTime(date), recurrence, holidayRule });
  };

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t("schedule.title")}</DialogTitle>
          <DialogDescription>{t("schedule.text")}</DialogDescription>
        </DialogHeader>
        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          <div className="space-y-1.5">
            <Label htmlFor="schedule-body">{t("schedule.body")}</Label>
            <Textarea
              id="schedule-body"
              value={body}
              rows={4}
              maxLength={4096}
              onChange={(e) => setBody(e.target.value)}
            />
          </div>
          <div className="grid gap-4 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label htmlFor="schedule-at">{t("schedule.at")}</Label>
              <DateInput
                id="schedule-at"
                type="datetime-local"
                value={at}
                onChange={(e) => setAt(e.target.value)}
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="schedule-repeat">{t("schedule.repeat")}</Label>
              <select
                id="schedule-repeat"
                className={SELECT_CLASS}
                value={recurrence}
                onChange={(e) => {
                  const next = e.target.value as ScheduleRecurrence;
                  setRecurrence(next);
                  if (next === "ONCE" && holidayRule === "SKIP") setHolidayRule("SEND");
                }}
              >
                {Object.entries(RECURRENCE_LABELS).map(([value, label]) => (
                  <option key={value} value={value}>
                    {label}
                  </option>
                ))}
              </select>
            </div>
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="schedule-holiday">{t("schedule.holiday")}</Label>
            <select
              id="schedule-holiday"
              className={SELECT_CLASS}
              value={holidayRule}
              onChange={(e) => setHolidayRule(e.target.value as ScheduleHolidayRule)}
            >
              <option value="SEND">{t("schedule.holiday.send")}</option>
              <option value="NEXT_WORKDAY">{t("schedule.holiday.next")}</option>
              {recurrence !== "ONCE" && <option value="SKIP">{t("schedule.holiday.skip")}</option>}
            </select>
          </div>
          {hasWindow && <p className="text-sm text-muted-foreground">{t("schedule.windowHint")}</p>}
          {error && (
            <p role="alert" className="text-sm text-destructive">
              {error}
            </p>
          )}
          <div className="flex justify-end gap-2">
            <Button type="button" variant="outline" onClick={onClose}>
              {t("common.cancel")}
            </Button>
            <Button type="submit" disabled={isSubmitting}>
              {t("schedule.save")}
            </Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  );
}
