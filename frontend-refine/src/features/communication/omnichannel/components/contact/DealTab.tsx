import { useState } from "react";
import { Plus } from "lucide-react";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { OpportunitiesPanel } from "@/features/masterdata/contacts/components/OpportunitiesPanel";
import { useCustomer360 } from "@/features/masterdata/contacts/hooks/useContacts";
import { ContactDealDialog } from "@/features/sales/pipeline/components/ContactDealDialog";
import { SalesGuide } from "@/features/sales/playbook/components/SalesGuide";
import { PanelState } from "./PanelState";

type Props = { companyId: string; contactId: string };

export function DealTab({ companyId, contactId }: Props) {
  const { can } = useAuthorization();
  const customer = useCustomer360(companyId, contactId);
  const [creating, setCreating] = useState(false);
  const [chosen, setChosen] = useState("");
  const open = (customer.data?.opportunities ?? []).filter((deal) => deal.status === "OPEN");
  const guided = open.find((deal) => deal.id === chosen) ?? open[0];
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
      {guided && (
        <section aria-label={t("playbook.title")} className="space-y-3 border-t pt-3">
          <h3 className="text-sm font-semibold">{t("playbook.title")}</h3>
          {open.length > 1 && (
            <select
              aria-label={t("playbook.chooseDeal")}
              className="h-9 w-full rounded-md border border-input bg-background px-2 text-sm"
              value={guided.id}
              onChange={(e) => setChosen(e.target.value)}
            >
              {open.map((deal) => (
                <option key={deal.id} value={deal.id}>
                  {deal.title}
                </option>
              ))}
            </select>
          )}
          <SalesGuide companyId={companyId} opportunityId={guided.id} />
        </section>
      )}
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
