import { useState } from "react";
import { Plus } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { TasksPanel } from "@/features/masterdata/contacts/components/TasksPanel";
import { useCustomer360 } from "@/features/masterdata/contacts/hooks/useContacts";
import { CreateTaskDialog } from "@/features/sales/tasks/components/CreateTaskDialog";
import { PanelState } from "./PanelState";

export function PendingTab({
  companyId,
  contactId,
  conversationId,
}: {
  companyId: string;
  contactId: string;
  conversationId: string;
}) {
  const { can } = useAuthorization();
  const customer = useCustomer360(companyId, contactId);
  const [creating, setCreating] = useState(false);
  return (
    <div className="space-y-3">
      {can("task:create") && (
        <Button type="button" size="sm" className="w-full" onClick={() => setCreating(true)}>
          <Plus className="h-4 w-4" />
          {t("task.new")}
        </Button>
      )}
      <PanelState query={customer}>
        {customer.data && <TasksPanel tasks={customer.data.tasks} />}
      </PanelState>
      {creating && (
        <CreateTaskDialog
          contactId={contactId}
          conversationId={conversationId}
          onClose={() => setCreating(false)}
        />
      )}
    </div>
  );
}
