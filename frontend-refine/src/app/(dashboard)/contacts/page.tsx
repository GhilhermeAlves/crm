import { redirect } from "next/navigation";
import { ROUTES } from "@/lib/constants";

/**
 * Endereço antigo: contatos e pessoas são o mesmo cadastro (mesmo id), e a lista fica
 * em Pessoas. A ficha /contacts/[id] continua.
 */
export default function LegacyContactsPage() {
  redirect(ROUTES.PEOPLE);
}
