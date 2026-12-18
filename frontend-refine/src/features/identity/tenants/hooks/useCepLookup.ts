"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { onlyDigits } from "@/lib/masks";
import { fetchAddressByCep, type ViaCepAddress } from "../services/cep.service";

/**
 * Busca o endereço assim que o CEP tem 8 dígitos (chame `lookup` a cada
 * digitação). Não repete a busca do mesmo CEP; apagar um dígito libera de novo.
 * Falha de rede não apaga nada nem mostra erro; CEP inexistente marca `notFound`.
 */
export function useCepLookup(onFound: (address: ViaCepAddress) => void) {
  const lastSearched = useRef("");
  const onFoundRef = useRef(onFound);
  useEffect(() => {
    onFoundRef.current = onFound;
  }, [onFound]);
  const [loading, setLoading] = useState(false);
  const [notFound, setNotFound] = useState(false);

  const lookup = useCallback(async (value: string) => {
    const digits = onlyDigits(value);
    if (digits.length !== 8) {
      lastSearched.current = "";
      setNotFound(false);
      return;
    }
    if (digits === lastSearched.current) return;
    lastSearched.current = digits;
    setNotFound(false);
    setLoading(true);
    try {
      const address = await fetchAddressByCep(digits);
      if (address) onFoundRef.current(address);
      else setNotFound(true);
    } catch {
      // Falha de rede: mantém o que já foi digitado.
    } finally {
      setLoading(false);
    }
  }, []);

  return { lookup, loading, notFound };
}
