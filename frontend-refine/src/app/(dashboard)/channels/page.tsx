import { redirect } from "next/navigation";
import { ROUTES } from "@/lib/constants";

/** Endereço antigo: os canais agora ficam em Conexões › Canais. */
export default function LegacyChannelsPage() {
  redirect(ROUTES.CHANNELS);
}
