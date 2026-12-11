"use client";

import { Copy } from "lucide-react";
import { toast } from "sonner";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { cn } from "@/lib/utils";
import { useCheckStep, useSalesGuide } from "../hooks/usePlaybook";
import type { PlaybookItem, PlaybookItemKind } from "../types/playbook.types";
import { formatDay } from "../utils/playbook";

type Props = { companyId: string | null; opportunityId: string };

const copy = (text: string) =>
  navigator.clipboard
    .writeText(text)
    .then(() => toast.success(t("playbook.copied")))
    .catch(() => toast.error(t("playbook.copyError")));

/** Passos da etapa atual e o que o manual sugere para esta oportunidade. */
export function SalesGuide({ companyId, opportunityId }: Props) {
  const { can } = useAuthorization();
  const { data, isError } = useSalesGuide(companyId, opportunityId);
  const check = useCheckStep(companyId, opportunityId);
  if (isError) {
    return (
      <p role="alert" className="text-sm text-muted-foreground">
        {t("playbook.loadError")}
      </p>
    );
  }
  if (!data) return <Skeleton className="h-32 w-full" />;
  if (data.steps.length === 0 && data.items.length === 0) {
    return <p className="text-sm text-muted-foreground">{t("playbook.guideEmpty")}</p>;
  }

  const canCheck = data.open && (can("opportunity:update") || can("opportunity:move"));
  const of = (kind: PlaybookItemKind) => data.items.filter((item) => item.kind === kind);

  return (
    <div className="space-y-4 text-sm">
      {data.steps.length > 0 && (
        <section className="space-y-2">
          <h3 className="font-semibold">
            {t("playbook.guideSteps", {
              stage: data.stageName ?? "",
              done: data.steps.filter((step) => step.done).length,
              total: data.steps.length,
            })}
          </h3>
          <ul className="space-y-2">
            {data.steps.map((step) => (
              <li key={step.id} className="flex items-start gap-2">
                <Checkbox
                  id={`step-${opportunityId}-${step.id}`}
                  className="mt-0.5"
                  checked={step.done}
                  disabled={!canCheck || check.isPending}
                  onCheckedChange={(done) => check.mutate({ itemId: step.id, done: done === true })}
                />
                <div className="min-w-0">
                  <label
                    htmlFor={`step-${opportunityId}-${step.id}`}
                    className={cn("break-words", step.done && "text-muted-foreground line-through")}
                  >
                    {step.text}
                  </label>
                  {step.required && !step.done && (
                    <span className="ml-1 text-xs font-medium text-amber-700 dark:text-amber-400">
                      {t("playbook.required")}
                    </span>
                  )}
                  {step.done && step.doneBy && (
                    <p className="text-xs text-muted-foreground">{step.doneBy}</p>
                  )}
                </div>
              </li>
            ))}
          </ul>
        </section>
      )}
      <Group title={t("playbook.questions")} items={of("QUESTION")} />
      <Group title={t("playbook.objections")} items={of("OBJECTION")} copyable />
      <Group title={t("playbook.offers")} items={of("OFFER")} copyable />
      <Group title={t("playbook.cases")} items={of("CASE")} copyable />
    </div>
  );
}

function Group({
  title,
  items,
  copyable,
}: {
  title: string;
  items: PlaybookItem[];
  copyable?: boolean;
}) {
  if (items.length === 0) return null;
  return (
    <section className="space-y-2">
      <h3 className="font-semibold">{title}</h3>
      <ul className="space-y-2">
        {items.map((item) => (
          <li key={item.id} className="rounded-md border p-2">
            <div className="flex items-start justify-between gap-2">
              <div className="min-w-0">
                {item.title && <p className="break-words font-medium">{item.title}</p>}
                <p className="whitespace-pre-wrap break-words">{item.body}</p>
                {item.endsOn && (
                  <p className="text-xs text-muted-foreground">
                    {t("playbook.validUntil", { date: formatDay(item.endsOn) })}
                  </p>
                )}
              </div>
              {copyable && (
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  className="h-7 w-7 shrink-0"
                  aria-label={t("playbook.copy")}
                  title={t("playbook.copy")}
                  onClick={() => copy(item.body)}
                >
                  <Copy className="h-4 w-4" />
                </Button>
              )}
            </div>
          </li>
        ))}
      </ul>
    </section>
  );
}
