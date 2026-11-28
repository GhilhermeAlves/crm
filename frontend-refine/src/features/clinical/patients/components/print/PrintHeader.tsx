"use client";

import { useTenant } from "@/features/identity/tenants/hooks/useTenants";

/** Cabeçalho das impressões do paciente: dados da clínica (logo, endereço, telefone). */
export function useClinicHeader(companyId: string | null) {
  const tenant = useTenant(companyId ?? "");
  const t = tenant.data;
  const a = t?.address;
  return {
    settled: !tenant.isLoading,
    clinic: t
      ? {
          name: t.tradingName || t.legalName,
          logoUrl: t.logoUrl,
          addressLine: a
            ? [
                [a.street, a.number].filter(Boolean).join(", "),
                a.neighborhood,
                [a.city, a.state].filter(Boolean).join(" / "),
              ]
                .filter(Boolean)
                .join(" - ")
            : "",
          phone: t.phone,
        }
      : null,
  };
}

export function PrintHeader({
  clinic,
  title,
  subtitle,
}: {
  clinic: ReturnType<typeof useClinicHeader>["clinic"];
  title: string;
  subtitle?: string;
}) {
  return (
    <header className="flex items-start justify-between gap-4 border-b pb-4">
      <div className="flex items-center gap-3">
        {clinic?.logoUrl && (
          // eslint-disable-next-line @next/next/no-img-element
          <img src={clinic.logoUrl} alt={clinic.name} className="h-14 w-auto object-contain" />
        )}
        <div>
          <p className="text-base font-semibold">{clinic?.name}</p>
          {clinic?.addressLine && <p className="text-xs">{clinic.addressLine}</p>}
          {clinic?.phone && <p className="text-xs">{clinic.phone}</p>}
        </div>
      </div>
      <div className="text-right">
        <h1 className="text-lg font-semibold">{title}</h1>
        {subtitle && <p className="text-xs">{subtitle}</p>}
      </div>
    </header>
  );
}
