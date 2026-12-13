import { redirect } from "next/navigation";
import { ROUTES } from "@/lib/constants";

/** Endereço antigo: o Telegram agora fica em Conexões › Integrações. */
export default function LegacyTelegramSettingsPage() {
  redirect(ROUTES.SETTINGS_TELEGRAM);
}
