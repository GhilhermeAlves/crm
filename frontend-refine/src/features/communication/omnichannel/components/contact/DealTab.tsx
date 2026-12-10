import { useState } from "react";
import { Plus } from "lucide-react";
import { useQueryClient } from "@tanstack/react-query";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Label } from "@/components/ui/label";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { OpportunitiesPanel } from "@/features/masterdata/contacts/components/OpportunitiesPanel";
import { useCustomer360 } from "@/features/masterdata/contacts/hooks/useContacts";
import { CreateOpportunityForm } from "@/features/sales/pipeline/components/CreateOpportunityForm";
import { useCreateOpportunity } from "@/features/sales/pipeline/hooks/useOpportunities";
import { usePipelines } from "@/features/sales/pipeline/hooks/usePipelines";
import { PanelState } from "./PanelState";

type Props = { companyId: string; contactId: string };

function NewDealDialog({ companyId, contactId, onClose }: Props & { onClose: () => void }) {
  const queryClient = useQueryClient();
  const pipelines = usePipelines(companyId);
  const active = (pipelines.data ?? []).filter((p) => p.active);
  const [chosen, setChosen] = useState("");
  const pipelineId = chosen || active[0]?.id || null;
  const create = useCreateOpportunity(companyId, pipelineId);

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent aria-describedby={undefined}>
        <DialogHeader>
          <DialogTitle>{t("panel.deal.new")}</DialogTitle>
        </DialogHeader>
        <PanelState query={pipelines}>
          {!pipelineId ? (
            <p className="text-sm text-muted-foreground">{t("panel.deal.noPipeline")}</p>
          ) : (
            <>
              {active.length > 1 && (
                <div className="space-y-2">
                  <Label htmlFor="panel-pipeline">{t("panel.deal.pipeline")}</Label>
                  <select
                    id="panel-pipeline"
                    className="h-10 w-full rounded-md border bg-background px-3 text-sm"
                    value={pipelineId}
                    onChange={(e) => setChosen(e.target.value)}
                  >
                    {active.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.name}
                      </option>
                    ))}
                  </select>
                </div>
              )}
              <CreateOpportunityForm
                contactId={contactId}
                onCancel={onClose}
                isLoading={create.isPending}
                onSubmit={(values) =>
                  create.mutate(values, {
                    onSuccess: () => {
                      queryClient.invalidateQueries({ queryKey: ["customer360", companyId] });
                      onClose();
                    },
                  })
                }
              />
            </>
          )}
        </PanelState>
      </DialogContent>
    </Dialog>
  );
}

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
        <NewDealDialog
          companyId={companyId}
          contactId={contactId}
          onClose={() => setCreating(false)}
        />
      )}
    </div>
  );
}
