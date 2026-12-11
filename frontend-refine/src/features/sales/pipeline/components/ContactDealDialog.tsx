import { useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { t } from "@/i18n";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Label } from "@/components/ui/label";
import { Skeleton } from "@/components/ui/skeleton";
import { useCreateOpportunity } from "../hooks/useOpportunities";
import { usePipelines } from "../hooks/usePipelines";
import { CreateOpportunityForm } from "./CreateOpportunityForm";

type Props = { companyId: string; contactId: string; onClose: () => void };

/** Nova oportunidade de um cliente já escolhido. */
export function ContactDealDialog({ companyId, contactId, onClose }: Props) {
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
        {pipelines.isLoading ? (
          <Skeleton className="h-24 w-full" />
        ) : !pipelineId ? (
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
      </DialogContent>
    </Dialog>
  );
}
