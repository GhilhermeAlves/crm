"use client";

import { Link2 } from "lucide-react";
import { toast } from "sonner";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Skeleton } from "@/components/ui/skeleton";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { FilesTab } from "@/features/communication/omnichannel/components/contact/FilesTab";
import { OpportunitiesPanel } from "@/features/masterdata/contacts/components/OpportunitiesPanel";
import { useCustomer360 } from "@/features/masterdata/contacts/hooks/useContacts";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useMoveCard } from "../../hooks/useBoard";
import { useOpportunityDetails } from "../../hooks/useDetails";
import { useReopenOpportunity } from "../../hooks/useOpportunities";
import { formatCurrency, useOpportunityPermissions } from "../../schemas/pipeline.schema";
import type { OpportunityDetails, ReasonKind } from "../../types/pipeline.types";
import { opportunityLink } from "../../utils/link";
import { OpportunityTimeline } from "../OpportunityTimeline";
import { ActivitiesTab } from "./ActivitiesTab";
import { DealConversation } from "./DealConversation";
import { LeoNextStep } from "./LeoNextStep";
import { ItemsTab } from "./ItemsTab";
import { StageTrail } from "./StageTrail";
import { SummaryTab } from "./SummaryTab";

type Props = {
  companyId: string | null;
  id: string;
  onConclude: (opportunity: { id: string; title: string }, kind: ReasonKind) => void;
  onClose: () => void;
  /** Aba que abre primeiro. */
  initialTab?: "summary" | "conversation" | "activities";
};

/** Ficha da oportunidade. */
export function OpportunityDialog({ companyId, id, onConclude, onClose, initialTab }: Props) {
  const { data, isError } = useOpportunityDetails(companyId, id);
  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-h-[92vh] max-w-5xl overflow-y-auto">
        {data ? (
          <Details
            companyId={companyId}
            details={data}
            onConclude={onConclude}
            initialTab={initialTab}
          />
        ) : (
          <>
            <DialogHeader>
              <DialogTitle>{t("funnel.detail.title")}</DialogTitle>
              <DialogDescription role={isError ? "alert" : undefined}>
                {t(isError ? "funnel.detail.loadError" : "funnel.detail.loading")}
              </DialogDescription>
            </DialogHeader>
            {!isError && <Skeleton className="h-64 w-full" />}
          </>
        )}
      </DialogContent>
    </Dialog>
  );
}

function Details({
  companyId,
  details,
  onConclude,
  initialTab,
}: {
  companyId: string | null;
  details: OpportunityDetails;
  onConclude: Props["onConclude"];
  initialTab?: Props["initialTab"];
}) {
  const { opportunity, summary } = details;
  const { can } = useAuthorization();
  const { canMove, canUpdate, canWin, canLose } = useOpportunityPermissions();
  const move = useMoveCard(companyId, opportunity.pipelineId);
  const reopen = useReopenOpportunity(companyId);
  const open = opportunity.status === "OPEN";
  const canEdit = open && canUpdate;

  const copyLink = () =>
    navigator.clipboard
      .writeText(window.location.origin + opportunityLink(opportunity.id))
      .then(() => toast.success(t("funnel.detail.linkCopied")))
      .catch(() => toast.error(t("funnel.detail.linkError")));

  return (
    <>
      <DialogHeader>
        <DialogTitle>
          {summary.number != null && (
            <span className="mr-2 font-normal text-muted-foreground">#{summary.number}</span>
          )}
          {opportunity.title}
        </DialogTitle>
        <DialogDescription>
          {[
            summary.pipelineName,
            formatCurrency(opportunity.value),
            !open && t(opportunity.status === "WON" ? "funnel.event.won" : "funnel.event.lost"),
          ]
            .filter(Boolean)
            .join(" · ")}
        </DialogDescription>
      </DialogHeader>
      <StageTrail
        details={details}
        disabled={move.isPending}
        onMove={
          open && canMove ? (stageId) => move.mutate({ card: opportunity, stageId }) : undefined
        }
      />
      <div className="flex flex-wrap gap-2">
        {open && canWin && (
          <Button size="sm" onClick={() => onConclude(opportunity, "WON")}>
            {t("funnel.card.win")}
          </Button>
        )}
        {open && canLose && (
          <Button variant="outline" size="sm" onClick={() => onConclude(opportunity, "LOST")}>
            {t("funnel.card.lose")}
          </Button>
        )}
        {!open && (canWin || canLose) && (
          <Button
            variant="outline"
            size="sm"
            disabled={reopen.isPending}
            onClick={() => reopen.mutate(opportunity.id)}
          >
            {t("funnel.reopen.action")}
          </Button>
        )}
        <Button variant="ghost" size="sm" onClick={copyLink}>
          <Link2 className="mr-2 h-4 w-4" />
          {t("funnel.detail.copyLink")}
        </Button>
      </div>
      <Tabs defaultValue={initialTab ?? "summary"}>
        <TabsList className="h-auto flex-wrap">
          <TabsTrigger value="summary">{t("funnel.detail.tabSummary")}</TabsTrigger>
          <TabsTrigger value="leo">{t("leo.tab")}</TabsTrigger>
          <TabsTrigger value="items">{t("funnel.detail.tabItems")}</TabsTrigger>
          {can("activity:read") && (
            <TabsTrigger value="activities">{t("funnel.detail.tabActivities")}</TabsTrigger>
          )}
          {can("omnichannel:read") && (
            <TabsTrigger value="conversation">{t("funnel.detail.tabConversation")}</TabsTrigger>
          )}
          {can("contact:read") && (
            <TabsTrigger value="deals">{t("funnel.detail.tabDeals")}</TabsTrigger>
          )}
          {can("contact:read") && companyId && (
            <TabsTrigger value="files">{t("funnel.detail.tabFiles")}</TabsTrigger>
          )}
          <TabsTrigger value="history">{t("funnel.history.title")}</TabsTrigger>
        </TabsList>
        <TabsContent value="summary" className="pt-2">
          <SummaryTab companyId={companyId} details={details} canEdit={canEdit} />
        </TabsContent>
        <TabsContent value="leo" className="pt-2">
          <LeoNextStep
            companyId={companyId}
            opportunityId={opportunity.id}
            pipelineId={opportunity.pipelineId}
          />
        </TabsContent>
        <TabsContent value="items" className="pt-2">
          <ItemsTab companyId={companyId} details={details} canEdit={canEdit} />
        </TabsContent>
        <TabsContent value="activities" className="pt-2">
          <ActivitiesTab
            companyId={companyId}
            opportunityId={opportunity.id}
            contactId={opportunity.contactId}
          />
        </TabsContent>
        <TabsContent value="conversation" className="pt-2">
          <DealConversation
            conversationId={details.conversationId}
            contactId={opportunity.contactId}
          />
        </TabsContent>
        <TabsContent value="deals" className="pt-2">
          <ContactDeals companyId={companyId} contactId={opportunity.contactId} />
        </TabsContent>
        <TabsContent value="files" className="pt-2">
          {companyId && <FilesTab companyId={companyId} contactId={opportunity.contactId} />}
        </TabsContent>
        <TabsContent value="history" className="pt-2">
          <OpportunityTimeline companyId={companyId} id={opportunity.id} />
        </TabsContent>
      </Tabs>
    </>
  );
}

/** Os outros negócios do mesmo contato. */
function ContactDeals({ companyId, contactId }: { companyId: string | null; contactId: string }) {
  const { data } = useCustomer360(companyId, contactId);
  if (!data) return <Skeleton className="h-24 w-full" />;
  return (
    <OpportunitiesPanel
      opportunities={data.opportunities}
      openCount={data.openOpportunities}
      openValue={data.openValue}
    />
  );
}
