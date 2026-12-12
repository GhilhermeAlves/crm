"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";

/** O manual de vendas virou a documentação do Léo: links antigos vão para a página nova. */
export default function PlaybookRedirect() {
  const router = useRouter();
  useEffect(() => {
    router.replace(`/pipeline/leo${window.location.search}`);
  }, [router]);
  return null;
}
