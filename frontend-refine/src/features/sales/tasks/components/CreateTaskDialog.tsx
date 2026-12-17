"use client";

import { useRef, type ReactNode } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { t } from "@/i18n";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { DateInput } from "@/components/ui/date-input";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useAuthorization } from "@/features/identity/auth/hooks/useAuthorization";
import { useContacts } from "@/features/masterdata/contacts/hooks/useContacts";
import { ContactCombobox } from "@/features/sales/scheduling/components/ContactCombobox";
import { useCreateTask, useTaskAssignees } from "../hooks/useTasks";
import {
  createTaskSchema,
  TASK_PRIORITIES,
  TASK_TYPES,
  type CreateTaskFormValues,
} from "../schemas/task.schema";
import { TASK_PRIORITY_LABELS, TASK_TYPE_LABELS } from "../types/task.types";

type Props = {
  onClose: () => void;
  /** Cliente já definido pela tela: o campo não aparece. */
  contactId?: string;
  conversationId?: string;
};

const SELECT_CLASS = "h-10 w-full rounded-md border border-input bg-background px-3 text-sm";

function Field({ id, label, children }: { id: string; label: string; children: ReactNode }) {
  return (
    <div className="space-y-2">
      <Label htmlFor={id}>{label}</Label>
      {children}
    </div>
  );
}

/** Nova atividade. Monte só quando for abrir: o formulário começa limpo. */
export function CreateTaskDialog({ onClose, contactId, conversationId }: Props) {
  const { user } = useAuth();
  const { can } = useAuthorization();
  const companyId = user?.companyId ?? null;
  const askContact = !contactId && can("contact:read");
  const { data: contacts = [] } = useContacts(askContact ? companyId : null);
  const { data: people = [] } = useTaskAssignees(companyId);
  const create = useCreateTask(companyId);
  const again = useRef(false);
  const { register, handleSubmit, watch, setValue, setFocus, formState } =
    useForm<CreateTaskFormValues>({
      resolver: zodResolver(createTaskSchema),
      defaultValues: {
        title: "",
        description: "",
        dueAt: "",
        priority: "MEDIUM",
        type: "INTERNAL",
        assigneeId: user?.id,
        contactId,
      },
    });

  const submit = handleSubmit((values) =>
    create.mutate(
      { ...values, dueAt: values.dueAt || undefined, conversationId },
      {
        onSuccess: () => {
          if (!again.current) return onClose();
          // Continua com o mesmo responsável, cliente e tipo.
          setValue("title", "");
          setValue("description", "");
          setFocus("title");
        },
      },
    ),
  );

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent aria-describedby={undefined}>
        <DialogHeader>
          <DialogTitle>{t("task.new")}</DialogTitle>
        </DialogHeader>
        <form onSubmit={submit} className="space-y-4">
          <Field id="task-title" label={t("task.title")}>
            <Input id="task-title" placeholder={t("task.titleHint")} {...register("title")} />
            {formState.errors.title && (
              <p className="text-sm text-destructive">{formState.errors.title.message}</p>
            )}
          </Field>
          <div className="grid gap-4 sm:grid-cols-2">
            <Field id="task-due" label={t("task.due")}>
              <DateInput id="task-due" type="datetime-local" {...register("dueAt")} />
            </Field>
            <Field id="task-type" label={t("task.type")}>
              <select id="task-type" className={SELECT_CLASS} {...register("type")}>
                {TASK_TYPES.map((type) => (
                  <option key={type} value={type}>
                    {TASK_TYPE_LABELS[type]}
                  </option>
                ))}
              </select>
            </Field>
            <Field id="task-assignee" label={t("task.assignee")}>
              <select
                id="task-assignee"
                className={SELECT_CLASS}
                value={watch("assigneeId") ?? ""}
                onChange={(e) => setValue("assigneeId", e.target.value || undefined)}
              >
                <option value="">{t("task.noAssignee")}</option>
                {people.map((person) => (
                  <option key={person.id} value={person.id}>
                    {person.name}
                  </option>
                ))}
              </select>
            </Field>
            <Field id="task-priority" label={t("task.priority")}>
              <select id="task-priority" className={SELECT_CLASS} {...register("priority")}>
                {TASK_PRIORITIES.map((priority) => (
                  <option key={priority} value={priority}>
                    {TASK_PRIORITY_LABELS[priority]}
                  </option>
                ))}
              </select>
            </Field>
          </div>
          {askContact && (
            <div className="space-y-2">
              <p className="text-sm font-medium">{t("task.customer")}</p>
              <ContactCombobox
                contacts={contacts}
                value={watch("contactId")}
                onChange={(id) => setValue("contactId", id)}
                placeholder={t("task.customerHint")}
              />
            </div>
          )}
          <Field id="task-description" label={t("task.description")}>
            <Textarea id="task-description" {...register("description")} />
            {formState.errors.description && (
              <p className="text-sm text-destructive">{formState.errors.description.message}</p>
            )}
          </Field>
          <div className="flex flex-wrap justify-end gap-2">
            <Button type="button" variant="outline" onClick={onClose}>
              {t("common.cancel")}
            </Button>
            <Button
              type="submit"
              variant="outline"
              disabled={create.isPending}
              onClick={() => (again.current = true)}
            >
              {t("task.createAgain")}
            </Button>
            <Button
              type="submit"
              disabled={create.isPending}
              onClick={() => (again.current = false)}
            >
              {t("task.create")}
            </Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  );
}
