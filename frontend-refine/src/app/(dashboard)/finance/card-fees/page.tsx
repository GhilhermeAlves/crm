import { redirect } from "next/navigation";
import { ROUTES } from "@/lib/constants";

/** As taxas do cartão viraram uma aba da tela Simulador e taxas. */
export default function CardFeesPage() {
  redirect(ROUTES.FINANCE_CARD_FEES);
}
