"use client";

import { useState } from "react";
import Link from "next/link";
import { t } from "@/i18n";
import type { TaskBoardItem, TaskStatus } from "../types/task.types";
import { TASK_PRIORITY_LABELS, TASK_STATUS_LABELS, TASK_TYPE_LABELS } from "../types/task.types";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Check, RefreshCw, Play, X, Loader2 } from "lucide-react";

type Props = {
  /** Na ordem em que devem aparecer. */
  tasks: TaskBoardItem[];
  emptyText: string;
  isLoading?: boolean;
  canUpdate: boolean;
  busyId?: string | null;
  onChangeStatus: (id: string, status: TaskStatus) => void;
};

const priorityBadge: Record<string, "secondary" | "default" | "destructive"> = {
  LOW: "secondary",
  MEDIUM: "default",
  HIGH: "destructive",
};

/** O prazo não tem fuso: é mostrado como foi digitado. */
const formatDue = (value: string): string =>
  new Date(value).toLocaleString("pt-BR", { dateStyle: "short", timeStyle: "short" });

export function TaskList({
  tasks,
  emptyText,
  isLoading,
  canUpdate,
  busyId,
  onChangeStatus,
}: Props) {
  const [expandedId, setExpandedId] = useState<string | null>(null);

  if (isLoading) {
    return <p className="py-6 text-center text-sm text-muted-foreground">Carregando…</p>;
  }

  if (tasks.length === 0) {
    return <p className="py-6 text-center text-sm text-muted-foreground">{emptyText}</p>;
  }

  return (
    <ul className="divide-y divide-border">
      {tasks.map((task) => {
        const busy = busyId === task.id;
        return (
          <li key={task.id} className="py-3">
            <div className="flex items-start justify-between gap-2">
              <button
                type="button"
                className="flex-1 text-left"
                onClick={() => setExpandedId(expandedId === task.id ? null : task.id)}
              >
                <span
                  className={`text-sm font-medium ${
                    task.status === "COMPLETED" ? "text-muted-foreground line-through" : ""
                  }`}
                >
                  {task.title}
                </span>
                <div className="mt-1 flex flex-wrap items-center gap-2">
                  <Badge variant={priorityBadge[task.priority]}>
                    {TASK_PRIORITY_LABELS[task.priority]}
                  </Badge>
                  <Badge variant="outline">{TASK_TYPE_LABELS[task.type]}</Badge>
                  {task.status === "IN_PROGRESS" && (
                    <Badge variant="outline">{TASK_STATUS_LABELS[task.status]}</Badge>
                  )}
                  {task.dueAt && (
                    <span className="text-xs text-muted-foreground">
                      {t("task.dueAt", { date: formatDue(task.dueAt) })}
                    </span>
                  )}
                </div>
              </button>

              {canUpdate && task.status !== "COMPLETED" && task.status !== "CANCELLED" && (
                <div className="flex shrink-0 items-center gap-1">
                  {task.status === "PENDING" && (
                    <Button
                      size="icon"
                      variant="ghost"
                      title="Iniciar"
                      disabled={busy}
                      onClick={() => onChangeStatus(task.id, "IN_PROGRESS")}
                    >
                      {busy ? <Loader2 className="animate-spin" /> : <Play />}
                    </Button>
                  )}
                  <Button
                    size="icon"
                    variant="ghost"
                    title="Concluir"
                    disabled={busy}
                    onClick={() => onChangeStatus(task.id, "COMPLETED")}
                  >
                    {busy ? <Loader2 className="animate-spin" /> : <Check />}
                  </Button>
                  {task.status === "PENDING" && (
                    <Button
                      size="icon"
                      variant="ghost"
                      title="Cancelar"
                      disabled={busy}
                      onClick={() => onChangeStatus(task.id, "CANCELLED")}
                    >
                      <X />
                    </Button>
                  )}
                </div>
              )}

              {canUpdate && task.status === "COMPLETED" && (
                <Button
                  size="icon"
                  variant="ghost"
                  title="Reabrir"
                  disabled={busy}
                  onClick={() => onChangeStatus(task.id, "PENDING")}
                >
                  {busy ? <Loader2 className="animate-spin" /> : <RefreshCw />}
                </Button>
              )}
            </div>

            <p className="mt-1 flex flex-wrap gap-x-3 text-xs text-muted-foreground">
              <span>{task.assigneeName ?? t("task.noAssignee")}</span>
              {task.contactId && task.contactName && (
                <Link href={`/contacts/${task.contactId}`} className="hover:underline">
                  {task.contactName}
                </Link>
              )}
              {task.conversationId && (
                <Link
                  href={`/inbox?conversation=${task.conversationId}`}
                  className="hover:underline"
                >
                  {t("profile.openConversation")}
                </Link>
              )}
            </p>

            {expandedId === task.id && task.description && (
              <p className="mt-2 pl-1 text-sm text-muted-foreground">{task.description}</p>
            )}
          </li>
        );
      })}
    </ul>
  );
}
