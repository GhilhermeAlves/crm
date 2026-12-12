"use client";

import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { opportunityFormSchema, type OpportunityFormValues } from "../schemas/pipeline.schema";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { DateTimePicker } from "@/components/ui/date-time-picker";
import { useAuth } from "@/features/identity/auth/hooks/useAuth";
import { useContacts } from "@/features/masterdata/contacts/hooks/useContacts";
import { ContactCombobox } from "@/features/sales/scheduling/components/ContactCombobox";

interface CreateOpportunityFormProps {
  /** Contato já definido pela tela: o campo não aparece. */
  contactId?: string;
  onSubmit: (values: {
    title: string;
    value: number | null;
    contactId: string;
    expectedCloseDate?: string;
    notes?: string;
  }) => void;
  onCancel?: () => void;
  isLoading?: boolean;
}

export function CreateOpportunityForm({
  contactId,
  onSubmit,
  onCancel,
  isLoading,
}: CreateOpportunityFormProps) {
  const { user } = useAuth();
  const { data: contacts = [] } = useContacts(contactId ? null : (user?.companyId ?? null));
  const {
    register,
    handleSubmit,
    setValue,
    watch,
    formState: { errors },
  } = useForm<OpportunityFormValues>({
    resolver: zodResolver(opportunityFormSchema),
    defaultValues: {
      title: "",
      value: "",
      contactId: contactId ?? "",
      expectedCloseDate: "",
      notes: "",
    },
  });

  return (
    <form
      onSubmit={handleSubmit((values) =>
        onSubmit({
          title: values.title,
          value: values.value.trim() === "" ? null : Number(values.value.replace(",", ".")),
          contactId: values.contactId,
          expectedCloseDate: values.expectedCloseDate
            ? `${values.expectedCloseDate.slice(0, 10)}T00:00:00`
            : undefined,
          notes: values.notes || undefined,
        }),
      )}
      className="space-y-4"
    >
      <div className="space-y-2">
        <Label htmlFor="title">Título *</Label>
        <Input id="title" placeholder="Ex.: Contrato anual" {...register("title")} />
        {errors.title && <p className="text-sm text-destructive">{errors.title.message}</p>}
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <div className="space-y-2">
          <Label htmlFor="value">Valor (R$)</Label>
          <Input
            id="value"
            type="text"
            inputMode="decimal"
            placeholder="0,00"
            {...register("value")}
          />
          {errors.value && <p className="text-sm text-destructive">{errors.value.message}</p>}
        </div>
        <div className="space-y-2">
          <Label htmlFor="expectedCloseDate">Previsão de fechamento</Label>
          <DateTimePicker
            dateOnly
            value={watch("expectedCloseDate") || undefined}
            onChange={(v) => setValue("expectedCloseDate", v)}
            placeholder="Selecione a data"
          />
        </div>
      </div>

      {!contactId && (
        <div className="space-y-2">
          <Label htmlFor="contactId">Contato *</Label>
          <ContactCombobox
            contacts={contacts}
            value={watch("contactId") || undefined}
            onChange={(id) => setValue("contactId", id ?? "", { shouldValidate: true })}
            placeholder="Busque pelo nome do contato"
          />
          {errors.contactId && (
            <p className="text-sm text-destructive">{errors.contactId.message}</p>
          )}
        </div>
      )}

      <div className="space-y-2">
        <Label htmlFor="notes">Notas</Label>
        <Textarea id="notes" rows={3} {...register("notes")} />
      </div>

      <div className="flex justify-end gap-3 pt-2">
        {onCancel && (
          <Button type="button" variant="outline" onClick={onCancel}>
            Cancelar
          </Button>
        )}
        <Button type="submit" disabled={isLoading}>
          {isLoading ? "Salvando..." : "Criar Oportunidade"}
        </Button>
      </div>
    </form>
  );
}
