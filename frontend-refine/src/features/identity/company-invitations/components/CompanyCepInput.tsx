"use client";

import { Input } from "@/components/ui/input";
import { maskCep } from "@/lib/masks";
import { useCepLookup } from "@/features/identity/tenants/hooks/useCepLookup";
import type { ViaCepAddress } from "@/features/identity/tenants/services/cep.service";
import type { CompanyPrefill } from "../types";

/** Completa o endereço com o que o CEP trouxe; o número fica como está. */
export function withCepAddress<T extends CompanyPrefill>(current: T, address: ViaCepAddress): T {
  return {
    ...current,
    addressStreet: address.street || current.addressStreet,
    addressNeighborhood: address.neighborhood || current.addressNeighborhood,
    addressCity: address.city || current.addressCity,
    addressState: address.state || current.addressState,
    addressComplement: current.addressComplement?.trim()
      ? current.addressComplement
      : address.complement || current.addressComplement,
  };
}

/**
 * Campo de CEP dos dados da empresa no convite: máscara 00000-000 e busca do
 * endereço ao digitar o 8º número.
 */
export function CompanyCepInput({
  id,
  value,
  onChange,
  onAddress,
}: {
  id: string;
  value: string;
  onChange: (value: string) => void;
  onAddress: (address: ViaCepAddress) => void;
}) {
  const cep = useCepLookup(onAddress);
  return (
    <>
      <Input
        id={id}
        value={value}
        inputMode="numeric"
        placeholder="00000-000"
        onChange={(e) => {
          const masked = maskCep(e.target.value);
          onChange(masked);
          void cep.lookup(masked);
        }}
      />
      {cep.loading && <p className="text-xs text-muted-foreground">Buscando endereço...</p>}
      {cep.notFound && <p className="text-xs text-destructive">CEP não encontrado.</p>}
    </>
  );
}
