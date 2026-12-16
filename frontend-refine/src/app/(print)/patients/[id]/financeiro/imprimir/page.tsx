"use client";

import { Suspense, useMemo } from "react";
import { useParams, useSearchParams } from "next/navigation";
import { format, parseISO } from "date-fns";
import { useCompanyId } from "@/features/identity/auth/hooks/useCompanyId";
import { usePatient } from "@/features/clinical/patients/hooks/usePatient";
import { useBudgets } from "@/features/clinical/budgets/hooks/useBudgets";
import { useAllTransactions } from "@/features/finance/hooks/useFinance";
import {
  PAYMENT_METHOD_LABELS,
  TRANSACTION_CATEGORY_LABELS,
  type FinancialTransaction,
} from "@/features/finance/types/finance.types";
import { summarizePatientTransactions } from "@/features/finance/utils/patient-summary";
import { centsToBRL } from "@/features/finance/utils/money";
import { usePrintWhenReady } from "@/features/clinical/patients/components/print/print-images";
import { formatCpf } from "@/lib/format";
import {
  PrintHeader,
  useClinicHeader,
} from "@/features/clinical/patients/components/print/PrintHeader";

function statusLabel(t: FinancialTransaction) {
  if (t.status === "CANCELLED") return "Cancelado";
  if (t.status === "PAID") return "Pago";
  return t.overdue ? "Atrasado" : "Pendente";
}

/**
 * Parte 4: extrato financeiro do paciente para imprimir (cobrança). Com ?debitos=1 sai a versão
 * interna da clínica, com as despesas do paciente (laboratório...) e o que sobra.
 */
export default function PatientStatementPrintPage() {
  return (
    <Suspense fallback={null}>
      <PatientStatement />
    </Suspense>
  );
}

function PatientStatement() {
  const internal = useSearchParams().get("debitos") === "1";
  const params = useParams<{ id: string }>();
  const companyId = useCompanyId();
  const contactId = params.id;
  const { data: patient } = usePatient(companyId, contactId);
  const { data: budgets } = useBudgets(companyId ?? "", contactId);
  const { data: transactions, isLoading } = useAllTransactions(companyId, {
    contactId,
    type: "INCOME",
  });
  const costsQuery = useAllTransactions(internal ? companyId : null, {
    contactId,
    type: "EXPENSE",
  });
  const costs = (costsQuery.data ?? [])
    .filter((t) => t.status !== "CANCELLED")
    .sort((a, b) => a.dueDate.localeCompare(b.dueDate));
  const costsCents = summarizePatientTransactions(costs).totalCents;
  const costsReady = !internal || costsQuery.isSuccess || costsQuery.isError;
  const { clinic, settled } = useClinicHeader(companyId);
  // Rascunho de orçamento gera receita prevista (BudgetDraftTransactionSync), com a
  // descrição "Orçamento: <título>". No extrato ela não é dívida: vai à parte, como previsto.
  const draftDescriptions = useMemo(
    () =>
      new Set(
        (budgets ?? []).filter((b) => b.status === "DRAFT").map((b) => `Orçamento: ${b.title}`),
      ),
    [budgets],
  );
  const { rows, forecast } = useMemo(() => {
    const active = (transactions ?? [])
      .filter((t) => t.status !== "CANCELLED")
      .sort((a, b) => a.dueDate.localeCompare(b.dueDate));
    const isForecast = (t: FinancialTransaction) =>
      t.status === "PENDING" && draftDescriptions.has(t.description);
    return {
      rows: active.filter((t) => !isForecast(t)),
      forecast: active.filter(isForecast),
    };
  }, [transactions, draftDescriptions]);
  const summary = useMemo(() => summarizePatientTransactions(rows), [rows]);
  const ready = Boolean(patient && budgets && !isLoading && settled && costsReady);

  usePrintWhenReady(ready);

  if (!ready || !patient) return <p className="p-8 text-sm">Carregando...</p>;

  const approved = (budgets ?? []).filter((b) => b.status === "APPROVED");

  return (
    <main className="mx-auto max-w-3xl space-y-6 p-8 text-sm">
      <PrintHeader
        clinic={clinic}
        title={internal ? "Extrato do paciente (uso interno)" : "Extrato do paciente"}
        subtitle={`Emitido em ${format(new Date(), "dd/MM/yyyy HH:mm")}`}
      />

      <section>
        <p>
          <strong>Paciente:</strong> {`${patient.firstName} ${patient.lastName ?? ""}`.trim()}
        </p>
        {patient.cpf && (
          <p>
            <strong>CPF:</strong> {formatCpf(patient.cpf)}
          </p>
        )}
      </section>

      <section className="grid grid-cols-4 gap-2">
        {[
          ["Total", summary.totalCents],
          ["Pago", summary.paidCents],
          ["Pendente", summary.pendingCents],
          ["Atrasado", summary.overdueCents],
        ].map(([label, value]) => (
          <div key={label as string} className="rounded border p-2">
            <p className="text-xs">{label}</p>
            <p className="font-semibold">{centsToBRL(value as number)}</p>
          </div>
        ))}
      </section>

      {approved.length > 0 && (
        <section>
          <h2 className="mb-1 font-semibold">Orçamentos aprovados</h2>
          <ul className="list-disc pl-5">
            {approved.map((b) => (
              <li key={b.id}>
                {b.title} — {centsToBRL(b.totalCents)}
              </li>
            ))}
          </ul>
        </section>
      )}

      <section>
        <h2 className="mb-1 font-semibold">Parcelas e pagamentos</h2>
        {rows.length === 0 ? (
          <p>Nenhum lançamento.</p>
        ) : (
          <table className="w-full border-collapse">
            <thead>
              <tr className="border-b text-left">
                <th className="py-1 pr-2">Vencimento</th>
                <th className="py-1 pr-2">Descrição</th>
                <th className="py-1 pr-2">Forma</th>
                <th className="py-1 pr-2 text-right">Valor</th>
                <th className="py-1 text-right">Situação</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((t) => (
                <tr key={t.id} className="border-b">
                  <td className="py-1 pr-2 tabular-nums">
                    {format(parseISO(t.dueDate), "dd/MM/yyyy")}
                  </td>
                  <td className="py-1 pr-2">{t.description}</td>
                  <td className="py-1 pr-2">{PAYMENT_METHOD_LABELS[t.paymentMethod]}</td>
                  <td className="py-1 pr-2 text-right tabular-nums">{centsToBRL(t.amountCents)}</td>
                  <td className="py-1 text-right">{statusLabel(t)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      {internal && (
        <section>
          <h2 className="mb-1 font-semibold">Débitos da clínica com este paciente</h2>
          {costsQuery.isError ? (
            <p>Não foi possível carregar os débitos. Feche e imprima de novo.</p>
          ) : costs.length === 0 ? (
            <p>Nenhum débito.</p>
          ) : (
            <table className="w-full border-collapse">
              <thead>
                <tr className="border-b text-left">
                  <th className="py-1 pr-2">Data</th>
                  <th className="py-1 pr-2">Categoria</th>
                  <th className="py-1 pr-2">Descrição</th>
                  <th className="py-1 pr-2 text-right">Valor</th>
                  <th className="py-1 text-right">Situação</th>
                </tr>
              </thead>
              <tbody>
                {costs.map((t) => (
                  <tr key={t.id} className="border-b">
                    <td className="py-1 pr-2 tabular-nums">
                      {format(parseISO(t.dueDate), "dd/MM/yyyy")}
                    </td>
                    <td className="py-1 pr-2">{TRANSACTION_CATEGORY_LABELS[t.category]}</td>
                    <td className="py-1 pr-2">{t.description}</td>
                    <td className="py-1 pr-2 text-right tabular-nums">
                      {centsToBRL(t.amountCents)}
                    </td>
                    <td className="py-1 text-right">{statusLabel(t)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          {!costsQuery.isError && (
            <p className="mt-2">
              Pago pelo paciente {centsToBRL(summary.paidCents)} − débitos {centsToBRL(costsCents)}{" "}
              = <strong>{centsToBRL(summary.paidCents - costsCents)}</strong>
            </p>
          )}
        </section>
      )}

      {forecast.length > 0 && (
        <section>
          <h2 className="mb-1 font-semibold">Previsto (orçamentos não aprovados)</h2>
          <p className="mb-1 text-xs">
            Valores de orçamentos em aberto. Não são cobrança e não entram nos totais acima.
          </p>
          <ul className="list-disc pl-5">
            {forecast.map((t) => (
              <li key={t.id}>
                {t.description.replace(/^Orçamento: /, "")} — {centsToBRL(t.amountCents)}
              </li>
            ))}
          </ul>
        </section>
      )}

      <p className="pt-8 text-xs">
        Saldo em aberto: {centsToBRL(summary.pendingCents + summary.overdueCents)}
      </p>
    </main>
  );
}
