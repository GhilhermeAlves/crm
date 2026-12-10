"use client";

import { ListChecks } from "lucide-react";
import { t } from "@/i18n";
import { ReasonList } from "@/components/common/ReasonList";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { useChangeCloseReason, useCloseReasons } from "../hooks/useOmnichannel";

/** Motivos oferecidos ao finalizar uma conversa. */
export function CloseReasonsCard({ canEdit }: { canEdit: boolean }) {
  const { data: reasons = [], isLoading, isError } = useCloseReasons();
  const change = useChangeCloseReason();
  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2 text-base">
          <ListChecks className="h-4 w-4" />
          {t("reason.title")}
        </CardTitle>
        <p className="text-sm text-muted-foreground">{t("reason.text")}</p>
      </CardHeader>
      <CardContent>
        <ReasonList
          reasons={reasons}
          isLoading={isLoading}
          isError={isError}
          canEdit={canEdit}
          change={change}
          removeText={(name) => t("reason.removeText", { name })}
        />
      </CardContent>
    </Card>
  );
}
