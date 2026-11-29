"use client";

import { useEffect, useId, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { Loader2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Label } from "@/components/ui/label";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Textarea } from "@/components/ui/textarea";
import { TrichologyService } from "../services/trichology.service";
import type { ScalpExam } from "../types/trichology.types";

const EMPTY: ScalpExam = {
  erythema: null,
  scaling: null,
  oiliness: null,
  pattern: null,
  ostiaPreserved: null,
  tugTest: null,
  scale: null,
  scaleGrade: null,
  notes: null,
};

const NONE = "__none";

const INTENSITY = [
  { value: "AUSENTE", label: "Ausente" },
  { value: "LEVE", label: "Leve" },
  { value: "MODERADO", label: "Moderado" },
  { value: "INTENSO", label: "Intenso" },
];

export const SCALE_GRADES: Record<string, string[]> = {
  NORWOOD: ["I", "II", "IIa", "III", "IIIa", "III vertex", "IV", "IVa", "V", "Va", "VI", "VII"],
  LUDWIG: ["I", "II", "III"],
  SINCLAIR: ["1", "2", "3", "4", "5"],
};

function errorMessage(error: unknown, fallback: string) {
  return (
    (error as { response?: { data?: { message?: string } } })?.response?.data?.message ?? fallback
  );
}

type Option = { value: string; label: string };

function Field({
  id,
  label,
  value,
  options,
  disabled,
  onChange,
}: {
  id: string;
  label: string;
  value: string | null;
  options: Option[];
  disabled: boolean;
  onChange: (v: string | null) => void;
}) {
  return (
    <div className="space-y-1">
      <Label htmlFor={id}>{label}</Label>
      <Select
        value={value ?? NONE}
        disabled={disabled}
        onValueChange={(v) => onChange(v === NONE ? null : v)}
      >
        <SelectTrigger id={id}>
          <SelectValue />
        </SelectTrigger>
        <SelectContent>
          <SelectItem value={NONE}>Não avaliado</SelectItem>
          {options.map((o) => (
            <SelectItem key={o.value} value={o.value}>
              {o.label}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
    </div>
  );
}

/** Exame do couro cabeludo, tug test e escala de classificação (entram no laudo). */
export function ScalpExamCard({
  companyId,
  contactId,
  assessmentId,
  editable,
}: {
  companyId: string;
  contactId: string;
  assessmentId: string;
  editable: boolean;
}) {
  const uid = useId();
  const qc = useQueryClient();
  const key = ["trichology", "scalp-exam", companyId, contactId, assessmentId];
  const query = useQuery({
    queryKey: key,
    queryFn: () => TrichologyService.scalpExam(companyId, contactId, assessmentId),
  });
  const [form, setForm] = useState<ScalpExam>(EMPTY);
  useEffect(() => {
    if (query.data) setForm({ ...EMPTY, ...query.data });
  }, [query.data]);

  const save = useMutation({
    mutationFn: () => TrichologyService.saveScalpExam(companyId, contactId, assessmentId, form),
    onSuccess: (saved) => {
      qc.setQueryData(key, saved);
      toast.success("Exame do couro cabeludo salvo.");
    },
    onError: (e) => toast.error(errorMessage(e, "Não foi possível salvar")),
  });

  const set = <K extends keyof ScalpExam>(k: K, v: ScalpExam[K]) =>
    setForm((cur) => ({ ...cur, [k]: v }));
  const disabled = !editable;

  return (
    <section className="space-y-3">
      <h3 className="text-sm font-semibold">Exame do couro cabeludo e classificação</h3>
      <div className="grid gap-3 sm:grid-cols-3">
        <Field
          id={`${uid}-ery`}
          label="Eritema"
          value={form.erythema}
          options={INTENSITY}
          disabled={disabled}
          onChange={(v) => set("erythema", v as ScalpExam["erythema"])}
        />
        <Field
          id={`${uid}-sca`}
          label="Descamação"
          value={form.scaling}
          options={INTENSITY}
          disabled={disabled}
          onChange={(v) => set("scaling", v as ScalpExam["scaling"])}
        />
        <Field
          id={`${uid}-oil`}
          label="Oleosidade"
          value={form.oiliness}
          options={INTENSITY}
          disabled={disabled}
          onChange={(v) => set("oiliness", v as ScalpExam["oiliness"])}
        />
        <Field
          id={`${uid}-pat`}
          label="Padrão"
          value={form.pattern}
          options={[
            { value: "NAO_CICATRICIAL", label: "Não cicatricial" },
            { value: "CICATRICIAL", label: "Cicatricial" },
          ]}
          disabled={disabled}
          onChange={(v) => set("pattern", v as ScalpExam["pattern"])}
        />
        <Field
          id={`${uid}-ost`}
          label="Óstios foliculares"
          value={form.ostiaPreserved == null ? null : form.ostiaPreserved ? "SIM" : "NAO"}
          options={[
            { value: "SIM", label: "Preservados" },
            { value: "NAO", label: "Reduzidos/ausentes" },
          ]}
          disabled={disabled}
          onChange={(v) => set("ostiaPreserved", v == null ? null : v === "SIM")}
        />
        <Field
          id={`${uid}-tug`}
          label="Tug test (fragilidade da haste)"
          value={form.tugTest}
          options={[
            { value: "NEGATIVO", label: "Negativo" },
            { value: "POSITIVO", label: "Positivo" },
          ]}
          disabled={disabled}
          onChange={(v) => set("tugTest", v as ScalpExam["tugTest"])}
        />
        <Field
          id={`${uid}-scale`}
          label="Escala de classificação"
          value={form.scale}
          options={[
            { value: "NORWOOD", label: "Norwood-Hamilton (masculino)" },
            { value: "LUDWIG", label: "Ludwig (feminino)" },
            { value: "SINCLAIR", label: "Sinclair (feminino)" },
          ]}
          disabled={disabled}
          onChange={(v) =>
            setForm((cur) => ({ ...cur, scale: v as ScalpExam["scale"], scaleGrade: null }))
          }
        />
        {form.scale && (
          <Field
            id={`${uid}-grade`}
            label="Grau"
            value={form.scaleGrade}
            options={SCALE_GRADES[form.scale].map((g) => ({ value: g, label: g }))}
            disabled={disabled}
            onChange={(v) => set("scaleGrade", v)}
          />
        )}
      </div>
      <div className="space-y-1">
        <Label htmlFor={`${uid}-notes`}>Observações do couro cabeludo</Label>
        <Textarea
          id={`${uid}-notes`}
          rows={2}
          maxLength={2000}
          value={form.notes ?? ""}
          disabled={disabled}
          onChange={(e) => set("notes", e.target.value)}
        />
      </div>
      {editable && (
        <Button
          type="button"
          variant="outline"
          onClick={() => save.mutate()}
          disabled={save.isPending}
        >
          {save.isPending && <Loader2 className="mr-2 h-4 w-4 animate-spin" />} Salvar exame do
          couro cabeludo
        </Button>
      )}
    </section>
  );
}
