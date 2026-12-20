"use client";

import { Plus, Trash2 } from "lucide-react";
import {
  useWatch,
  type Control,
  type FieldArrayWithId,
  type UseFormSetValue,
} from "react-hook-form";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { FormControl, FormField, FormItem, FormLabel, FormMessage } from "@/components/ui/form";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useMembers } from "@/features/identity/members/hooks/useMembers";
import {
  AI_EMAIL_TRIGGERS,
  WORKFLOW_ACTION_LABELS,
  type WorkflowTrigger,
} from "../../types/workflow.types";
import { AiEmailActionFields } from "./AiEmailActionFields";
import {
  ACTIVITY_TYPES,
  ACTIVITY_TYPE_LABELS,
  TASK_PRIORITIES,
  TASK_PRIORITY_LABELS,
  WORKFLOW_ACTION_TYPES,
  type WorkflowFormValues,
} from "../../schemas/workflow.schema";

type ActionBuilderProps = {
  control: Control<WorkflowFormValues>;
  fields: Array<FieldArrayWithId<WorkflowFormValues, "actions", "id">>;
  setValue: UseFormSetValue<WorkflowFormValues>;
  trigger: WorkflowTrigger;
  onAdd: () => void;
  onRemove: (index: number) => void;
};

export function ActionBuilder({
  control,
  fields,
  setValue,
  trigger,
  onAdd,
  onRemove,
}: ActionBuilderProps) {
  return (
    <>
      <div className="flex items-center justify-between">
        <h3 className="text-sm font-semibold">Ações</h3>
        <Button type="button" variant="outline" size="sm" onClick={onAdd}>
          <Plus className="mr-2 h-4 w-4" />
          Adicionar ação
        </Button>
      </div>

      {fields.map((field, index) => (
        <ActionItem
          key={field.id}
          control={control}
          setValue={setValue}
          trigger={trigger}
          index={index}
          onRemove={() => onRemove(index)}
        />
      ))}
    </>
  );
}

function ActionItem({
  control,
  setValue,
  trigger,
  index,
  onRemove,
}: {
  control: Control<WorkflowFormValues>;
  setValue: UseFormSetValue<WorkflowFormValues>;
  trigger: WorkflowTrigger;
  index: number;
  onRemove: () => void;
}) {
  const actionType = useWatch({ control, name: `actions.${index}.actionType` });
  const conditions = useWatch({ control, name: "conditions" });
  const stageName = conditions?.find(
    (c) => c.field === "opportunity.stage" && c.operator === "EQUALS" && c.value,
  )?.value;
  const emailAllowed = AI_EMAIL_TRIGGERS.includes(trigger);

  return (
    <div className="space-y-3 rounded-md border p-4">
      <div className="flex items-center justify-between gap-3">
        <FormField
          control={control}
          name={`actions.${index}.actionType`}
          render={({ field }) => (
            <FormItem className="flex-1">
              <Select value={field.value} onValueChange={field.onChange}>
                <FormControl>
                  <SelectTrigger>
                    <SelectValue placeholder="Tipo de ação" />
                  </SelectTrigger>
                </FormControl>
                <SelectContent>
                  {WORKFLOW_ACTION_TYPES.filter(
                    (at) => at !== "SEND_AI_EMAIL" || emailAllowed || actionType === at,
                  ).map((at) => (
                    <SelectItem key={at} value={at}>
                      {WORKFLOW_ACTION_LABELS[at]}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
              <FormMessage />
            </FormItem>
          )}
        />
        <Button type="button" variant="ghost" size="icon" onClick={onRemove}>
          <Trash2 className="h-4 w-4" />
        </Button>
      </div>

      {actionType === "SEND_AI_EMAIL" ? (
        <>
          {!emailAllowed && (
            <p className="text-xs text-destructive">
              E-mail da IA só vale para negócio parado, criado ou que mudou de etapa.
            </p>
          )}
          <AiEmailActionFields
            index={index}
            control={control}
            setValue={setValue}
            stageName={stageName}
          />
        </>
      ) : actionType === "SEND_WHATSAPP_MESSAGE" ? (
        <FormField
          control={control}
          name={`actions.${index}.message`}
          render={({ field }) => (
            <FormItem>
              <FormLabel>Mensagem</FormLabel>
              <FormControl>
                <Textarea
                  rows={4}
                  placeholder="Olá {{contato.primeiroNome}}, sentimos sua falta hoje. Quer remarcar?"
                  {...field}
                />
              </FormControl>
              <p className="text-xs text-muted-foreground">
                Variáveis: {"{{contato.nome}}"}, {"{{contato.primeiroNome}}"},{" "}
                {"{{contato.telefone}}"}. Vai pelo canal de WhatsApp ativo; contato sem telefone é
                ignorado.
              </p>
              <FormMessage />
            </FormItem>
          )}
        />
      ) : actionType === "SEND_NOTIFICATION" ? (
        <>
          <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
            <MemberField control={control} index={index} label="Destinatário" />
            <FormField
              control={control}
              name={`actions.${index}.title`}
              render={({ field }) => (
                <FormItem>
                  <FormLabel>Título</FormLabel>
                  <FormControl>
                    <Input placeholder="Ex.: Paciente faltou" {...field} />
                  </FormControl>
                  <FormMessage />
                </FormItem>
              )}
            />
          </div>
          <FormField
            control={control}
            name={`actions.${index}.message`}
            render={({ field }) => (
              <FormItem>
                <FormLabel>Mensagem</FormLabel>
                <FormControl>
                  <Textarea rows={2} placeholder="Texto da notificação" {...field} />
                </FormControl>
                <FormMessage />
              </FormItem>
            )}
          />
        </>
      ) : actionType === "EXECUTE_CAMPAIGN" ? (
        <FormField
          control={control}
          name={`actions.${index}.campaignId`}
          render={({ field }) => (
            <FormItem>
              <FormLabel>ID da campanha</FormLabel>
              <FormControl>
                <Input placeholder="Cole o ID da campanha" {...field} />
              </FormControl>
              <FormMessage />
            </FormItem>
          )}
        />
      ) : (
        <>
          <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
            <FormField
              control={control}
              name={`actions.${index}.title`}
              render={({ field }) => (
                <FormItem>
                  <FormLabel>
                    {actionType === "CREATE_TASK" ? "Título da tarefa" : "Assunto da atividade"}
                  </FormLabel>
                  <FormControl>
                    <Input placeholder="Ex.: Entrar em contato" {...field} />
                  </FormControl>
                  <FormMessage />
                </FormItem>
              )}
            />
            {actionType === "CREATE_TASK" ? (
              <FormField
                control={control}
                name={`actions.${index}.priority`}
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Prioridade</FormLabel>
                    <Select value={field.value} onValueChange={field.onChange}>
                      <FormControl>
                        <SelectTrigger>
                          <SelectValue placeholder="Prioridade" />
                        </SelectTrigger>
                      </FormControl>
                      <SelectContent>
                        {TASK_PRIORITIES.map((p) => (
                          <SelectItem key={p} value={p}>
                            {TASK_PRIORITY_LABELS[p]}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                    <FormMessage />
                  </FormItem>
                )}
              />
            ) : (
              <FormField
                control={control}
                name={`actions.${index}.activityType`}
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Tipo</FormLabel>
                    <Select value={field.value} onValueChange={field.onChange}>
                      <FormControl>
                        <SelectTrigger>
                          <SelectValue placeholder="Tipo" />
                        </SelectTrigger>
                      </FormControl>
                      <SelectContent>
                        {ACTIVITY_TYPES.map((t) => (
                          <SelectItem key={t} value={t}>
                            {ACTIVITY_TYPE_LABELS[t]}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                    <FormMessage />
                  </FormItem>
                )}
              />
            )}
          </div>

          {actionType === "CREATE_TASK" && (
            <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
              <FormField
                control={control}
                name={`actions.${index}.dueInDays`}
                render={({ field }) => (
                  <FormItem>
                    <FormLabel>Vencimento (dias)</FormLabel>
                    <FormControl>
                      <Input type="number" min={0} placeholder="0 = sem vencimento" {...field} />
                    </FormControl>
                    <FormMessage />
                  </FormItem>
                )}
              />
              <MemberField
                control={control}
                index={index}
                label="Responsável"
                emptyLabel="Responsável do negócio"
              />
            </div>
          )}

          <FormField
            control={control}
            name={`actions.${index}.description`}
            render={({ field }) => (
              <FormItem>
                <FormLabel>Descrição</FormLabel>
                <FormControl>
                  <Textarea rows={2} placeholder="Detalhes" {...field} />
                </FormControl>
                <FormMessage />
              </FormItem>
            )}
          />
        </>
      )}
    </div>
  );
}

const INHERIT = "__inherit__";

/** Membro da equipe; com emptyLabel, a opção vazia herda (ex.: responsável do negócio). */
function MemberField({
  control,
  index,
  label,
  emptyLabel,
}: {
  control: Control<WorkflowFormValues>;
  index: number;
  label: string;
  emptyLabel?: string;
}) {
  const { user } = useAuth();
  const { data: members = [] } = useMembers(user?.companyId ?? null);
  return (
    <FormField
      control={control}
      name={`actions.${index}.userId`}
      render={({ field }) => (
        <FormItem>
          <FormLabel>{label}</FormLabel>
          <Select
            value={field.value || (emptyLabel ? INHERIT : undefined)}
            onValueChange={(v) => field.onChange(v === INHERIT ? undefined : v)}
          >
            <FormControl>
              <SelectTrigger aria-label={label}>
                <SelectValue placeholder="Escolha" />
              </SelectTrigger>
            </FormControl>
            <SelectContent>
              {emptyLabel && <SelectItem value={INHERIT}>{emptyLabel}</SelectItem>}
              {members.map((m) => (
                <SelectItem key={m.userId} value={m.userId}>
                  {m.name}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          <FormMessage />
        </FormItem>
      )}
    />
  );
}
