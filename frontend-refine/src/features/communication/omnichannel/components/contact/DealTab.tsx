import { useState } from "react";
import { Plus } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { OpportunitiesPanel } from "@/features/masterdata/contacts/components/OpportunitiesPanel";
import { useCustomer360 } from "@/features/masterdata/contacts/hooks/useContacts";
import { ContactDealDialog } from "@/features/sales/pipeline/components/ContactDealDialog";
import { PanelState } from "./PanelState";

type Props = { companyId: string; contactId: string };

export function DealTab({ companyId, contactId }: Props) {
  const { can } = useAuthorization();
  const customer = useCustomer360(companyId, contactId);
  const [creating, setCreating] = useState(false);
  return (
    <div className="space-y-3">
      {can("opportunity:create") && can("pipeline:view") && (
        <Button type="button" size="sm" className="w-full" onClick={() => setCreating(true)}>
          <Plus className="h-4 w-4" />
          {t("panel.deal.new")}
        </Button>
      )}
      <PanelState query={customer}>
        {customer.data && (
          <OpportunitiesPanel
            opportunities={customer.data.opportunities}
            openCount={customer.data.openOpportunities}
            openValue={customer.data.openValue}
          />
        )}
      </PanelState>
      {creating && (
        <ContactDealDialog
          companyId={companyId}
          contactId={contactId}
          onClose={() => setCreating(false)}
        />
      )}
    </div>
  );
}
