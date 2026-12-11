"use client";

import Link from "next/link";
import { t } from "@/i18n";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { ROUTES } from "@/lib/constants";
import { useTaskSummary } from "../hooks/useTasks";

/** Visão do time: atividades por pessoa, clientes sem resposta e oportunidades paradas. */
export function TeamCard({ companyId }: { companyId: string | null }) {
  const { data } = useTaskSummary(companyId);
  if (!data) return null;
  const alerts = [
    { value: data.waitingCustomers, label: t("task.team.waiting"), href: "/inbox" },
    { value: data.stalledDeals, label: t("task.team.stalled"), href: ROUTES.PIPELINE },
  ].filter((alert) => alert.value !== null);

  return (
    <Card>
      <CardHeader className="pb-4">
        <CardTitle className="text-base font-semibold">{t("task.team")}</CardTitle>
      </CardHeader>
      <CardContent className="space-y-4">
        {alerts.length > 0 && (
          <div className="grid grid-cols-2 gap-3">
            {alerts.map((alert) => (
              <Link
                key={alert.href}
                href={alert.href}
                className="rounded-lg border p-3 hover:bg-muted/50"
              >
                <span className="block text-xl font-semibold tabular-nums">{alert.value}</span>
                <span className="text-xs text-muted-foreground">{alert.label}</span>
              </Link>
            ))}
          </div>
        )}
        {data.members.length === 0 ? (
          <p className="text-sm text-muted-foreground">{t("task.team.empty")}</p>
        ) : (
          <table className="w-full text-sm">
            <thead className="text-left text-xs text-muted-foreground">
              <tr>
                <th className="pb-2 font-medium">{t("task.team.person")}</th>
                <th className="pb-2 text-right font-medium">{t("task.bucket.overdue")}</th>
                <th className="pb-2 text-right font-medium">{t("task.bucket.today")}</th>
                <th className="pb-2 text-right font-medium">{t("task.bucket.upcoming")}</th>
              </tr>
            </thead>
            <tbody className="divide-y tabular-nums">
              {data.members.map((member) => (
                <tr key={member.userId ?? "none"}>
                  <td className="py-2">{member.name ?? t("task.noAssignee")}</td>
                  <td
                    className={
                      member.overdue > 0
                        ? "py-2 text-right font-semibold text-destructive"
                        : "py-2 text-right"
                    }
                  >
                    {member.overdue}
                  </td>
                  <td className="py-2 text-right">{member.today}</td>
                  <td className="py-2 text-right">{member.upcoming}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </CardContent>
    </Card>
  );
}
