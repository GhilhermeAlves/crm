"use client";

import { useState } from "react";
import Link from "next/link";
import { HeartPulse, Loader2, Plus, Search, UsersRound } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { EmptyState } from "@/components/common/EmptyState";
import { ErrorCard } from "@/components/common/ErrorCard";
import { ListPagination } from "@/components/common/ListPagination";
import { ROUTES } from "@/lib/constants";
import { cn } from "@/lib/utils";
import { Pill } from "@/features/masterdata/people/components/FormBits";
import {
  useCustomers,
  useHealthSegment,
  usePeoplePermissions,
} from "@/features/masterdata/people/hooks/usePeople";
import {
  formatDate,
  formatPhone,
  formatTaxId,
} from "@/features/masterdata/people/lib/people-labels";
import type { CustomerRow } from "@/features/masterdata/people/types/people.types";

function StatusPill({ customer }: { customer: CustomerRow }) {
  if (customer.blocked) return <Pill tone="red">Bloqueado</Pill>;
  return customer.active ? <Pill tone="green">Ativo</Pill> : <Pill>Inativo</Pill>;
}

function ClinicalRecordButton({ id, className }: { id: string; className?: string }) {
  return (
    <Button asChild size="sm" variant="outline" className={className}>
      <Link href={`${ROUTES.PATIENTS}/${id}`}>
        <HeartPulse className="mr-1 h-4 w-4" /> Ficha clínica
      </Link>
    </Button>
  );
}

/** Pessoas → Clientes; em Odontologia e Tricologia, Pacientes. Doc 22.3. */
export default function CustomersPage() {
  const health = useHealthSegment();
  const { canCreate } = usePeoplePermissions();
  const [draft, setDraft] = useState("");
  const [q, setQ] = useState("");
  const [upcoming, setUpcoming] = useState(false);
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(25);
  const { data, isLoading, isError, refetch, isFetching } = useCustomers({
    q,
    // Sem filtro de situação na tela: a lista abre só com ativos e a busca acha também os inativos.
    active: q ? undefined : "true",
    upcoming: upcoming || undefined,
    page,
    size,
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-2xl font-bold tracking-tight">{health ? "Pacientes" : "Clientes"}</h1>
        {canCreate && (
          <Button asChild>
            <Link href={`${ROUTES.PEOPLE}/new?role=CUSTOMER`}>
              <Plus className="mr-2 h-4 w-4" /> {health ? "Novo paciente" : "Novo cliente"}
            </Link>
          </Button>
        )}
      </div>

      <form
        className="space-y-3"
        onSubmit={(e) => {
          e.preventDefault();
          setQ(draft.trim());
          setPage(0);
        }}
      >
        <div className="flex gap-2">
          <div className="relative min-w-0 flex-1">
            <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground" />
            <Input
              value={draft}
              onChange={(e) => setDraft(e.target.value)}
              placeholder={health ? "Buscar por nome ou CPF" : "Buscar por nome ou CPF/CNPJ"}
              className="pl-9"
              aria-label={health ? "Buscar paciente" : "Buscar cliente"}
            />
          </div>
          <Button type="submit">Buscar</Button>
        </div>
        {health && (
          <label className="flex w-fit items-center gap-2 text-sm">
            <input
              type="checkbox"
              checked={upcoming}
              onChange={(e) => {
                setUpcoming(e.target.checked);
                setPage(0);
              }}
            />
            Com consulta futura
          </label>
        )}
      </form>

      {isLoading ? (
        <div className="flex items-center justify-center gap-2 py-20 text-muted-foreground">
          <Loader2 className="h-5 w-5 animate-spin" /> Carregando…
        </div>
      ) : isError ? (
        <ErrorCard
          message={`Não foi possível carregar os ${health ? "pacientes" : "clientes"}.`}
          onRetry={() => refetch()}
        />
      ) : !data || data.items.length === 0 ? (
        <EmptyState
          icon={<UsersRound className="h-8 w-8" />}
          title={`Nenhum ${health ? "paciente" : "cliente"} encontrado`}
          description={`Confira a busca ou cadastre um ${health ? "paciente" : "cliente"}.`}
        />
      ) : (
        <div className="space-y-4">
          {/* Celular e tablet: cartões, sem rolagem lateral. */}
          <ul className={cn("grid gap-3 sm:grid-cols-2 lg:hidden", isFetching && "opacity-60")}>
            {data.items.map((c) => (
              <li key={c.id} className="flex min-w-0 flex-col gap-3 rounded-lg border bg-card p-4">
                <div className="flex items-start justify-between gap-2">
                  <Link
                    href={`${ROUTES.PEOPLE}/${c.id}`}
                    className="min-w-0 break-words font-medium text-primary hover:underline"
                  >
                    {c.name}
                  </Link>
                  <StatusPill customer={c} />
                </div>
                <dl className="grid grid-cols-[auto_1fr] gap-x-3 gap-y-1 text-sm">
                  <dt className="text-muted-foreground">{health ? "CPF" : "CPF/CNPJ"}</dt>
                  <dd className="break-words text-right">{formatTaxId(c.taxId)}</dd>
                  <dt className="text-muted-foreground">Celular</dt>
                  <dd className="break-words text-right">{formatPhone(c.mobile)}</dd>
                  {health && c.recordNumber && (
                    <>
                      <dt className="text-muted-foreground">Prontuário</dt>
                      <dd className="min-w-0 break-words text-right">{c.recordNumber}</dd>
                    </>
                  )}
                  {health && c.healthPlan && (
                    <>
                      <dt className="text-muted-foreground">Convênio</dt>
                      <dd className="min-w-0 break-words text-right">{c.healthPlan}</dd>
                    </>
                  )}
                </dl>
                {health && c.patient && (
                  <ClinicalRecordButton id={c.id} className="mt-auto w-full" />
                )}
              </li>
            ))}
          </ul>

          <div className="hidden overflow-x-auto rounded-lg border lg:block">
            <table className="w-full text-sm">
              <thead className="bg-muted/50 text-left text-xs uppercase tracking-wide text-muted-foreground">
                <tr>
                  <th className="px-4 py-3">Nome</th>
                  <th className="px-4 py-3">CPF/CNPJ</th>
                  <th className="px-4 py-3">Celular</th>
                  {health ? (
                    <>
                      <th className="px-4 py-3">Prontuário</th>
                      <th className="hidden px-4 py-3 xl:table-cell">Convênio</th>
                    </>
                  ) : (
                    <th className="px-4 py-3">Código</th>
                  )}
                  <th className="hidden px-4 py-3 xl:table-cell">
                    {health ? "Paciente desde" : "Cliente desde"}
                  </th>
                  <th className="px-4 py-3">Situação</th>
                  {health && (
                    <th className="px-4 py-3">
                      <span className="sr-only">Ficha clínica</span>
                    </th>
                  )}
                </tr>
              </thead>
              <tbody className={isFetching ? "opacity-60" : undefined}>
                {data.items.map((c) => (
                  <tr key={c.id} className="border-t hover:bg-muted/30">
                    <td className="px-4 py-3">
                      <Link
                        href={`${ROUTES.PEOPLE}/${c.id}`}
                        className="font-medium text-primary hover:underline"
                      >
                        {c.name}
                      </Link>
                    </td>
                    <td className="whitespace-nowrap px-4 py-3">{formatTaxId(c.taxId)}</td>
                    <td className="whitespace-nowrap px-4 py-3">{formatPhone(c.mobile)}</td>
                    {health ? (
                      <>
                        <td className="px-4 py-3">{c.recordNumber ?? "—"}</td>
                        <td className="hidden px-4 py-3 xl:table-cell">{c.healthPlan ?? "—"}</td>
                      </>
                    ) : (
                      <td className="px-4 py-3">{c.customerCode ?? "—"}</td>
                    )}
                    <td className="hidden px-4 py-3 xl:table-cell">
                      {formatDate(c.customerSince)}
                    </td>
                    <td className="px-4 py-3">
                      <StatusPill customer={c} />
                    </td>
                    {health && (
                      <td className="px-4 py-3 text-right">
                        {c.patient && <ClinicalRecordButton id={c.id} />}
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <ListPagination
            page={page}
            pageSize={size}
            totalPages={Math.max(1, Math.ceil(data.total / size))}
            totalElements={data.total}
            onPageChange={setPage}
            onPageSizeChange={(s) => {
              setSize(s);
              setPage(0);
            }}
          />
        </div>
      )}
    </div>
  );
}
