import { redirect } from "next/navigation";
import { ROUTES } from "@/lib/constants";

/** Endereço antigo: a Central de Apps agora fica em Conexões. */
export default function LegacyAppsPage() {
  redirect(ROUTES.APPS);
}
