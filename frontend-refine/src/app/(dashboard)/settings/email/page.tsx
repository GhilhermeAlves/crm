import { redirect } from "next/navigation";
import { ROUTES } from "@/lib/constants";

/** Endereço antigo: o e-mail da empresa agora fica em Conexões › Integrações. */
export default function LegacyEmailSettingsPage() {
  redirect(ROUTES.SETTINGS_EMAIL);
}
