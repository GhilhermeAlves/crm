import { keepPreviousData, useMutation, useQuery } from "@tanstack/react-query";
import { t } from "@/i18n";
import { useMutationDefaults } from "@/lib/query/mutation-utils";
import { TaskService } from "../services/task.service";
import type {
  CreateTaskRequest,
  TaskBoardFilter,
  TaskBucket,
  TaskStatus,
  UpdateTaskRequest,
} from "../types/task.types";

/** Máximo aceito pelo servidor. */
export const TASK_PAGE_SIZE = 100;

export function useTasks(companyId: string | null, status?: TaskStatus) {
  return useQuery({
    queryKey: ["tasks", companyId, status ?? "all"],
    queryFn: () => TaskService.list(companyId as string, status),
    enabled: !!companyId,
  });
}

export function useTasksDueToday(companyId: string | null) {
  return useQuery({
    queryKey: ["tasks-due-today", companyId],
    queryFn: () => TaskService.dueToday(companyId as string),
    enabled: !!companyId,
  });
}

export function useTasksByOpportunity(companyId: string | null, opportunityId: string | null) {
  return useQuery({
    queryKey: ["tasks", companyId, "opportunity", opportunityId],
    queryFn: () => TaskService.listByOpportunity(companyId as string, opportunityId as string),
    enabled: !!companyId && !!opportunityId,
  });
}

/** Uma lista da tela, com os contadores das três. */
export function useTaskBoard(
  companyId: string | null,
  bucket: TaskBucket,
  filter: TaskBoardFilter,
) {
  return useQuery({
    queryKey: ["tasks", companyId, "board", bucket, filter],
    queryFn: () => TaskService.board(companyId as string, bucket, filter, TASK_PAGE_SIZE),
    enabled: !!companyId,
    placeholderData: keepPreviousData,
    // Uma atividade fica atrasada só com a passagem do tempo.
    refetchInterval: 60_000,
  });
}

export function useTaskSummary(companyId: string | null) {
  return useQuery({
    queryKey: ["tasks", companyId, "summary"],
    queryFn: () => TaskService.summary(companyId as string),
    enabled: !!companyId,
  });
}

/** Pessoas que podem receber uma atividade. */
export function useTaskAssignees(companyId: string | null) {
  return useQuery({
    queryKey: ["task-assignees", companyId],
    queryFn: () => TaskService.assignees(companyId as string),
    enabled: !!companyId,
    staleTime: 60_000,
  });
}

function invalidateTasksKeys(companyId: string | null): unknown[][] {
  return [
    ["customer360", companyId],
    ["tasks", companyId],
    ["tasks-due-today", companyId],
    ["operational-dashboard", companyId],
  ];
}

export function useCreateTask(companyId: string | null) {
  const { onSuccess, onError } = useMutationDefaults();
  return useMutation({
    mutationFn: (data: CreateTaskRequest) => TaskService.create(companyId as string, data),
    onSuccess: onSuccess({
      successMessage: t("toast.task.created"),
      invalidateKeys: invalidateTasksKeys(companyId),
    }),
    onError: onError({ errorMessage: t("toast.task.createError") }),
  });
}

export function useUpdateTask(companyId: string | null) {
  const { onSuccess, onError } = useMutationDefaults();
  return useMutation({
    mutationFn: ({ id, data }: { id: string; data: UpdateTaskRequest }) =>
      TaskService.update(companyId as string, id, data),
    onSuccess: onSuccess({
      successMessage: "Tarefa atualizada",
      invalidateKeys: invalidateTasksKeys(companyId),
    }),
    onError: onError({ errorMessage: "Erro ao atualizar tarefa" }),
  });
}

export function useChangeTaskStatus(companyId: string | null) {
  const { onSuccess, onError } = useMutationDefaults();
  return useMutation({
    mutationFn: ({ id, status }: { id: string; status: TaskStatus }) =>
      TaskService.changeStatus(companyId as string, id, status),
    onSuccess: onSuccess({
      invalidateKeys: invalidateTasksKeys(companyId),
    }),
    onError: onError({ errorMessage: "Erro ao atualizar status" }),
  });
}

export function useDeleteTask(companyId: string | null) {
  const { onSuccess, onError } = useMutationDefaults();
  return useMutation({
    mutationFn: (id: string) => TaskService.delete(companyId as string, id),
    onSuccess: onSuccess({
      successMessage: "Tarefa excluída",
      invalidateKeys: invalidateTasksKeys(companyId),
    }),
    onError: onError({ errorMessage: "Erro ao excluir tarefa" }),
  });
}
