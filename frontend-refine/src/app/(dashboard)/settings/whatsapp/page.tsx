import { redirect } from "next/navigation";
import { ROUTES } from "@/lib/constants";

/** Endereço antigo: a conexão do WhatsApp agora fica em Conexões › Integrações. */
export default function LegacyWhatsAppSettingsPage() {
  redirect(ROUTES.SETTINGS_WHATSAPP);
}
