import { t } from "@/i18n";
import type { ScheduleRecurrence } from "../types/omnichannel.types";

export const RECURRENCE_LABELS: Record<ScheduleRecurrence, string> = {
  ONCE: t("schedule.once"),
  DAILY: t("schedule.daily"),
  WEEKLY: t("schedule.weekly"),
  MONTHLY: t("schedule.monthly"),
};
