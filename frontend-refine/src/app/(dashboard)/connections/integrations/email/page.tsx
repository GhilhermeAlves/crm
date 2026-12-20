import { redirect } from "next/navigation";
import { ROUTES } from "@/lib/constants";

/**
 * Endereço antigo: o e-mail que envia convites e formulários agora é o canal de e-mail
 * conectado em Conexões › Canais.
 */
export default function LegacyEmailSettingsPage() {
  redirect(ROUTES.CHANNELS);
}
