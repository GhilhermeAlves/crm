"use client";

import { useParams } from "next/navigation";
import { format, parseISO } from "date-fns";
import { usePrintWhenReady } from "@/features/clinical/patients/components/print/print-images";
import { useCompanyId } from "@/features/identity/auth/hooks/useCompanyId";
import { usePatient } from "@/features/clinical/patients/hooks/usePatient";
import { useBudget } from "@/features/clinical/budgets/hooks/useBudgets";
import { useAssessment } from "@/features/clinical/trichology/hooks/useTrichology";
import { PAYMENT_METHOD_LABELS } from "@/features/finance/types/finance.types";
import { centsToBRL } from "@/features/finance/utils/money";
import {
  PrintHeader,
  useClinicHeader,
} from "@/features/clinical/patients/components/print/PrintHeader";

/** Seções do laudo que entram no resumo do fechamento (na ordem do laudo). */
const SUMMARY_KEYS = [
  "complaint",
  "scalpExam",
  "labs",
  "labOpinion",
  "analysis",
  "conduct",
  "evolution",
];

/** Parte 4: fechamento do tratamento — laudo resumido, plano, orçamento e parcelas. */
export default function TreatmentClosingPrintPage() {
  const params = useParams<{ id: string; exame: string }>();
  const companyId = useCompanyId();
  const contactId = params.id;
  const { data: patient } = usePatient(companyId, contactId);
  const { data: exam } = useAssessment(companyId ?? "", contactId, params.exame);
  const { data: budget, isLoading: budgetLoading } = useBudget(
    companyId ?? "",
    contactId,
    exam?.treatmentBudgetId ?? null,
  );
  const { clinic, settled } = useClinicHeader(companyId);
  const ready = Boolean(
    patient && exam && settled && (!exam.treatmentBudgetId || (!budgetLoading && budget)),
  );

  usePrintWhenReady(ready);

  if (!ready || !patient || !exam) return <p className="p-8 text-sm">Carregando...</p>;

  const sections = (exam.report?.sections ?? []).filter(
    (s) => s.content?.trim() && SUMMARY_KEYS.includes(s.key),
  );

  return (
    <main className="mx-auto max-w-3xl space-y-6 p-8 text-sm">
      <PrintHeader
        clinic={clinic}
        title="Fechamento do tratamento"
        subtitle={`Exame de ${format(parseISO(exam.createdAt), "dd/MM/yyyy")}`}
      />

      <section>
        <p>
          <strong>Paciente:</strong> {`${patient.firstName} ${patient.lastName ?? ""}`.trim()}
        </p>
        {exam.chiefComplaint && (
          <p>
            <strong>Queixa:</strong> {exam.chiefComplaint}
          </p>
        )}
      </section>

      <section className="space-y-2">
        <h2 className="font-semibold">Resumo da avaliação</h2>
        {sections.length === 0 ? (
          <p>O relatório do exame ainda não foi gerado.</p>
        ) : (
          sections.map((s) => (
            <div key={s.key}>
              <p className="font-medium">{s.title}</p>
              <p className="whitespace-pre-line">{s.content}</p>
            </div>
          ))
        )}
        {/* Laudo antigo, sem a seção do parecer: usa o parecer salvo no exame. */}
        {exam.labOpinion && !sections.some((s) => s.key === "labOpinion") && (
          <div>
            <p className="font-medium">Parecer do laboratório</p>
            <p className="whitespace-pre-line">{exam.labOpinion}</p>
          </div>
        )}
      </section>

      {budget ? (
        <section className="space-y-2">
          <h2 className="font-semibold">Plano de tratamento e orçamento</h2>
          <table className="w-full border-collapse">
            <thead>
              <tr className="border-b text-left">
                <th className="py-1 pr-2">Procedimento</th>
                <th className="py-1 text-right">Valor</th>
              </tr>
            </thead>
            <tbody>
              {budget.items.map((i) => (
                <tr key={i.procedureId} className="border-b">
                  <td className="py-1 pr-2">{i.name}</td>
                  <td className="py-1 text-right tabular-nums">{centsToBRL(i.priceCents)}</td>
                </tr>
              ))}
            </tbody>
          </table>
          <div className="text-right">
            {budget.discountCents > 0 && <p>Desconto: {centsToBRL(budget.discountCents)}</p>}
            <p className="font-semibold">Total: {centsToBRL(budget.totalCents)}</p>
            {budget.paymentMethod && (
              <p>
                {PAYMENT_METHOD_LABELS[budget.paymentMethod]}
                {budget.installments ? ` em ${budget.installments}x` : ""}
              </p>
            )}
          </div>
          {budget.installmentsList.length > 0 && (
            <table className="w-full border-collapse">
              <thead>
                <tr className="border-b text-left">
                  <th className="py-1 pr-2">Parcela</th>
                  <th className="py-1 pr-2">Vencimento</th>
                  <th className="py-1 text-right">Valor</th>
                </tr>
              </thead>
              <tbody>
                {budget.installmentsList.map((p, idx) => (
                  <tr key={p.id} className="border-b">
                    <td className="py-1 pr-2">{idx + 1}</td>
                    <td className="py-1 pr-2 tabular-nums">
                      {format(parseISO(p.dueDate), "dd/MM/yyyy")}
                    </td>
                    <td className="py-1 text-right tabular-nums">{centsToBRL(p.amountCents)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          {budget.status === "DRAFT" && (
            <p className="text-xs">Orçamento ainda não aprovado: valores sujeitos a ajuste.</p>
          )}
        </section>
      ) : (
        <p>Plano de tratamento ainda não gerado.</p>
      )}

      <footer className="space-y-6 pt-10 text-xs">
        {exam.verificationCode && (
          <p>
            Relatório verificável pelo código {exam.verificationCode}
            {exam.professionalName ? ` · ${exam.professionalName}` : ""}.
          </p>
        )}
        <div className="flex justify-between gap-8 pt-6">
          <p className="flex-1 border-t pt-1 text-center">Profissional</p>
          <p className="flex-1 border-t pt-1 text-center">Paciente</p>
        </div>
      </footer>
    </main>
  );
}
