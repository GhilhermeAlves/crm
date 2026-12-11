"use client";

import { useState } from "react";
import { Plus } from "lucide-react";
import { t } from "@/i18n";
import { PageTitle } from "@/components/common/PageTitle";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { CreateTaskDialog } from "@/features/sales/tasks/components/CreateTaskDialog";
import { TaskList } from "@/features/sales/tasks/components/TaskList";
import { TeamCard } from "@/features/sales/tasks/components/TeamCard";
import {
  TASK_PAGE_SIZE,
  useChangeTaskStatus,
  useTaskAssignees,
  useTaskBoard,
} from "@/features/sales/tasks/hooks/useTasks";
import { TASK_TYPES, useTaskPermissions } from "@/features/sales/tasks/schemas/task.schema";
import {
  TASK_TYPE_LABELS,
  type TaskBucket,
  type TaskStatus,
  type TaskType,
} from "@/features/sales/tasks/types/task.types";

const BUCKETS: { id: TaskBucket; label: string; empty: string }[] = [
  { id: "OVERDUE", label: t("task.bucket.overdue"), empty: t("task.empty.overdue") },
  { id: "TODAY", label: t("task.bucket.today"), empty: t("task.empty.today") },
  { id: "UPCOMING", label: t("task.bucket.upcoming"), empty: t("task.empty.upcoming") },
  { id: "DONE", label: t("task.bucket.done"), empty: t("task.empty.done") },
];

const SELECT_CLASS = "h-9 rounded-md border border-input bg-background px-2 text-sm";

/** Filtro de pessoa: "" = minhas, "all" = todas, senão o id. */
const ALL = "all";

export default function TasksPage() {
  const { user } = useAuth();
  const companyId = user?.companyId ?? null;
  const perms = useTaskPermissions();

  const [creating, setCreating] = useState(false);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [bucket, setBucket] = useState<TaskBucket>("TODAY");
  const [person, setPerson] = useState("");
  const [type, setType] = useState("");

  const { data: people = [] } = useTaskAssignees(companyId);
  const board = useTaskBoard(companyId, bucket, {
    ...(person === "" ? { mine: true } : person === ALL ? {} : { assigneeId: person }),
    ...(type ? { type: type as TaskType } : {}),
  });
  const changeStatus = useChangeTaskStatus(companyId);

  const handleStatus = (id: string, status: TaskStatus) => {
    setBusyId(id);
    changeStatus.mutate({ id, status }, { onSettled: () => setBusyId(null) });
  };

  const counts = board.data?.counts;
  const countOf: Partial<Record<TaskBucket, number | undefined>> = {
    OVERDUE: counts?.overdue,
    TODAY: counts?.today,
    UPCOMING: counts?.upcoming,
  };
  const items = board.data?.items ?? [];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <PageTitle>{t("task.page")}</PageTitle>
        {perms.canCreate && (
          <Button onClick={() => setCreating(true)}>
            <Plus className="mr-2 h-4 w-4" />
            {t("task.new")}
          </Button>
        )}
      </div>

      <div className="grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_380px]">
        <Card>
          <CardContent className="pt-6">
            <Tabs value={bucket} onValueChange={(value) => setBucket(value as TaskBucket)}>
              <div className="flex flex-wrap items-center justify-between gap-3">
                <TabsList className="h-auto flex-wrap">
                  {BUCKETS.map(({ id, label }) => (
                    <TabsTrigger key={id} value={id}>
                      {label}{" "}
                      {countOf[id] !== undefined && (
                        <span className="ml-1 tabular-nums">({countOf[id]})</span>
                      )}
                    </TabsTrigger>
                  ))}
                </TabsList>
                <div className="flex flex-wrap gap-2">
                  <select
                    className={SELECT_CLASS}
                    aria-label={t("task.filter.person")}
                    value={person}
                    onChange={(e) => setPerson(e.target.value)}
                  >
                    <option value="">{t("task.filter.mine")}</option>
                    <option value={ALL}>{t("task.filter.all")}</option>
                    {people
                      .filter((p) => p.id !== user?.id)
                      .map((p) => (
                        <option key={p.id} value={p.id}>
                          {p.name}
                        </option>
                      ))}
                  </select>
                  <select
                    className={SELECT_CLASS}
                    aria-label={t("task.filter.type")}
                    value={type}
                    onChange={(e) => setType(e.target.value)}
                  >
                    <option value="">{t("task.filter.anyType")}</option>
                    {TASK_TYPES.map((value) => (
                      <option key={value} value={value}>
                        {TASK_TYPE_LABELS[value]}
                      </option>
                    ))}
                  </select>
                </div>
              </div>
              {BUCKETS.map(({ id, empty }) => (
                <TabsContent key={id} value={id}>
                  {board.isError ? (
                    <p role="alert" className="py-6 text-center text-sm text-muted-foreground">
                      {t("task.error")}
                    </p>
                  ) : (
                    <TaskList
                      tasks={items}
                      emptyText={empty}
                      isLoading={board.isLoading || board.isPlaceholderData}
                      canUpdate={perms.canUpdate}
                      busyId={busyId}
                      onChangeStatus={handleStatus}
                    />
                  )}
                  {items.length === TASK_PAGE_SIZE && (
                    <p className="pt-3 text-center text-xs text-muted-foreground">
                      {t("task.limit", { n: TASK_PAGE_SIZE })}
                    </p>
                  )}
                </TabsContent>
              ))}
            </Tabs>
          </CardContent>
        </Card>
        <TeamCard companyId={companyId} />
      </div>

      {creating && <CreateTaskDialog onClose={() => setCreating(false)} />}
    </div>
  );
}
