import { useState } from "react";
import { Plus } from "lucide-react";
import { useQueryClient } from "@tanstack/react-query";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { TasksPanel } from "@/features/masterdata/contacts/components/TasksPanel";
import { useCustomer360 } from "@/features/masterdata/contacts/hooks/useContacts";
import { CreateTaskDialog } from "@/features/sales/tasks/components/CreateTaskDialog";
import { useCreateTask } from "@/features/sales/tasks/hooks/useTasks";
import { PanelState } from "./PanelState";

export function PendingTab({ companyId, contactId }: { companyId: string; contactId: string }) {
  const { can } = useAuthorization();
  const queryClient = useQueryClient();
  const customer = useCustomer360(companyId, contactId);
  const create = useCreateTask(companyId);
  const [creating, setCreating] = useState(false);
  return (
    <div className="space-y-3">
      {can("task:create") && (
        <Button type="button" size="sm" className="w-full" onClick={() => setCreating(true)}>
          <Plus className="h-4 w-4" />
          {t("panel.pending.new")}
        </Button>
      )}
      <PanelState query={customer}>
        {customer.data && <TasksPanel tasks={customer.data.tasks} />}
      </PanelState>
      {creating && (
        <CreateTaskDialog
          open
          onOpenChange={setCreating}
          isLoading={create.isPending}
          onSubmit={(values) =>
            create.mutate(
              { ...values, contactId },
              {
                onSuccess: () => {
                  queryClient.invalidateQueries({ queryKey: ["customer360", companyId] });
                  setCreating(false);
                },
              },
            )
          }
        />
      )}
    </div>
  );
}
