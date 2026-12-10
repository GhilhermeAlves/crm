"use client";

import { usePageEntityName } from "@/components/navigation/usePageEntityName";
import { useEffect } from "react";
import Link from "next/link";
import { useParams } from "next/navigation";
import {
  CalendarPlus,
  ChevronRight,
  Loader2,
  MessageSquare,
  PhoneCall,
  TrendingUp,
} from "lucide-react";
import { useQueryClient } from "@tanstack/react-query";
import { t } from "@/i18n";
import { Card, CardContent } from "@/components/ui/card";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { ROUTES } from "@/lib/constants";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import {
  useContact,
  useContactProfile,
  useCustomer360,
} from "@/features/masterdata/contacts/hooks/useContacts";
import { RelationshipCard } from "@/features/masterdata/contacts/components/RelationshipCard";
import { ContactDealDialog } from "@/features/sales/pipeline/components/ContactDealDialog";
import { formatCurrency } from "@/features/sales/pipeline/schemas/pipeline.schema";
import { ContactPatientAction } from "@/features/clinical/patients/components/ContactPatientAction";
import { ContactSummaryCard } from "@/features/masterdata/contacts/components/ContactSummaryCard";
import { NextActionCard } from "@/features/masterdata/contacts/components/NextActionCard";
import { OpportunitiesPanel } from "@/features/masterdata/contacts/components/OpportunitiesPanel";
import { TasksPanel } from "@/features/masterdata/contacts/components/TasksPanel";
import { TimelinePanel } from "@/features/masterdata/contacts/components/TimelinePanel";
import { CreateActivityDialog } from "@/features/sales/activities/components/CreateActivityDialog";
import { useCreateActivity } from "@/features/sales/activities/hooks/useActivities";
import { useActivityPermissions } from "@/features/sales/activities/schemas/activity.schema";
import { CreateTaskDialog } from "@/features/sales/tasks/components/CreateTaskDialog";
import { useCreateTask } from "@/features/sales/tasks/hooks/useTasks";
import { useTaskPermissions } from "@/features/sales/tasks/schemas/task.schema";
import { useState } from "react";

export default function Customer360Page() {
  const params = useParams<{ id: string }>();
  const contactId = params?.id;

  const { user } = useAuth();
  const companyId = user?.companyId ?? null;

  const { data: c360, isLoading, isError } = useCustomer360(companyId, contactId);
  const { data: contact } = useContact(companyId, contactId);
  const { data: profile } = useContactProfile(companyId, contactId);
  const { can } = useAuthorization();
  const [dealOpen, setDealOpen] = useState(false);
  usePageEntityName(contactId, [contact?.firstName, contact?.lastName].filter(Boolean).join(" "));
  const queryClient = useQueryClient();

  const activityPerms = useActivityPermissions();
  const taskPerms = useTaskPermissions();

  const createActivity = useCreateActivity(companyId);
  const createTask = useCreateTask(companyId);

  const [activityOpen, setActivityOpen] = useState(false);
  const [taskOpen, setTaskOpen] = useState(false);

  // Ações rápidas alteram o contexto; recarrega o Customer 360.
  useEffect(() => {
    if (createActivity.isSuccess || createTask.isSuccess) {
      queryClient.invalidateQueries({
        queryKey: ["customer360", companyId, contactId],
      });
    }
  }, [createActivity.isSuccess, createTask.isSuccess, companyId, contactId, queryClient]);

  if (isLoading) {
    return (
      <div className="flex items-center justify-center gap-2 py-20 text-muted-foreground">
        <Loader2 className="h-5 w-5 animate-spin" /> Carregando visão do cliente…
      </div>
    );
  }

  if (isError || !c360) {
    return (
      <p className="py-20 text-center text-sm text-destructive">
        Não foi possível carregar o Customer 360 deste contato.
      </p>
    );
  }

  const fullName = contact ? [contact.firstName, contact.lastName].filter(Boolean).join(" ") : "";

  return (
    <div className="space-y-6">
      <nav aria-label="Trilha de navegação" className="flex items-center gap-1 text-sm">
        <Link
          href={ROUTES.CONTACTS}
          className="text-muted-foreground transition-colors hover:text-foreground"
        >
          Contatos
        </Link>
        <ChevronRight className="h-3.5 w-3.5 text-muted-foreground" />
        <span className="font-medium text-foreground">{fullName || "Contato"}</span>
      </nav>

      <div className="flex flex-wrap justify-end gap-2">
        {contactId && (
          <ContactPatientAction
            companyId={companyId}
            contactId={contactId}
            isPatient={!!contact?.isPatient}
          />
        )}
        {profile?.conversationId && can("omnichannel:read") && (
          <Button size="sm" variant="outline" asChild>
            <Link href={`/inbox?conversation=${profile.conversationId}`}>
              <MessageSquare className="mr-1 h-4 w-4" /> {t("profile.openConversation")}
            </Link>
          </Button>
        )}
        {can("opportunity:create") && can("pipeline:view") && (
          <Button size="sm" variant="outline" onClick={() => setDealOpen(true)}>
            <TrendingUp className="mr-1 h-4 w-4" /> {t("panel.deal.new")}
          </Button>
        )}
        {activityPerms.canCreate && (
          <Button size="sm" onClick={() => setActivityOpen(true)}>
            <PhoneCall className="mr-1 h-4 w-4" /> Registrar atividade
          </Button>
        )}
        {taskPerms.canCreate && (
          <Button size="sm" variant="outline" onClick={() => setTaskOpen(true)}>
            <CalendarPlus className="mr-1 h-4 w-4" /> Nova tarefa
          </Button>
        )}
      </div>

      <ContactSummaryCard contact={c360.contact} />

      <NextActionCard nextAction={c360.nextAction} />

      <div className="grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_340px]">
        <div className="space-y-6">
          {profile && (
            <dl className="grid grid-cols-2 gap-3 sm:grid-cols-4">
              {[
                [t("profile.stat.tickets"), String(profile.tickets)],
                [t("profile.stat.closed"), String(profile.closedTickets)],
                [t("profile.stat.open"), formatCurrency(c360.openValue)],
                [t("profile.stat.won"), formatCurrency(profile.wonValue)],
              ].map(([label, value]) => (
                <div key={label} className="rounded-lg border bg-card p-4">
                  <dt className="text-xs text-muted-foreground">{label}</dt>
                  <dd className="text-lg font-semibold tabular-nums">{value}</dd>
                </div>
              ))}
            </dl>
          )}
          <Card>
            <CardContent className="pt-6">
              <Tabs defaultValue="deals">
                <TabsList>
                  <TabsTrigger value="deals">{t("profile.tab.deals")}</TabsTrigger>
                  <TabsTrigger value="tasks">{t("profile.tab.tasks")}</TabsTrigger>
                  <TabsTrigger value="timeline">{t("profile.tab.timeline")}</TabsTrigger>
                </TabsList>
                <TabsContent value="deals">
                  <OpportunitiesPanel
                    opportunities={c360.opportunities}
                    openCount={c360.openOpportunities}
                    openValue={c360.openValue}
                  />
                </TabsContent>
                <TabsContent value="tasks">
                  <TasksPanel tasks={c360.tasks} />
                </TabsContent>
                <TabsContent value="timeline">
                  <TimelinePanel events={c360.timeline} />
                </TabsContent>
              </Tabs>
            </CardContent>
          </Card>
        </div>
        {companyId && contactId && <RelationshipCard companyId={companyId} contactId={contactId} />}
      </div>

      {dealOpen && companyId && contactId && (
        <ContactDealDialog
          companyId={companyId}
          contactId={contactId}
          onClose={() => setDealOpen(false)}
        />
      )}

      <CreateActivityDialog
        open={activityOpen}
        onOpenChange={setActivityOpen}
        isLoading={createActivity.isPending}
        contactId={contactId}
        onSubmit={(values) => createActivity.mutate({ ...values, contactId })}
      />

      <CreateTaskDialog
        open={taskOpen}
        onOpenChange={setTaskOpen}
        isLoading={createTask.isPending}
        onSubmit={(values) =>
          createTask.mutate({ ...values, contactId }, { onSuccess: () => setTaskOpen(false) })
        }
      />
    </div>
  );
}
