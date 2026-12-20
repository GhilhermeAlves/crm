import { redirect } from "next/navigation";
import { ROUTES } from "@/lib/constants";

/** Endereço antigo: os produtos agora são uma aba do Catálogo. */
export default function LegacyProductsPage() {
  redirect(`${ROUTES.CATALOG}?tab=produtos`);
}
