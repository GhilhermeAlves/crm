"use client";

import { useState } from "react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { ActivityTimeline } from "@/features/sales/activities/components/ActivityTimeline";
import { CreateActivityDialog } from "@/features/sales/activities/components/CreateActivityDialog";
import { useActivities, useCreateActivity } from "@/features/sales/activities/hooks/useActivities";
import { useActivityPermissions } from "@/features/sales/activities/schemas/activity.schema";

type Props = { companyId: string | null; opportunityId: string; contactId: string };

export function ActivitiesTab({ companyId, opportunityId, contactId }: Props) {
  const [creating, setCreating] = useState(false);
  const { canCreate } = useActivityPermissions();
  const { data: activities = [], isLoading } = useActivities(companyId, { opportunityId });
  const create = useCreateActivity(companyId);
  return (
    <div className="space-y-3">
      {canCreate && (
        <Button variant="outline" size="sm" onClick={() => setCreating(true)}>
          {t("funnel.detail.addActivity")}
        </Button>
      )}
      <ActivityTimeline activities={activities} isLoading={isLoading} />
      {creating && (
        <CreateActivityDialog
          open
          onOpenChange={setCreating}
          isLoading={create.isPending}
          contactId={contactId}
          opportunityId={opportunityId}
          onSubmit={(values) =>
            create.mutate(
              { ...values, contactId, opportunityId },
              { onSuccess: () => setCreating(false) },
            )
          }
        />
      )}
    </div>
  );
}
