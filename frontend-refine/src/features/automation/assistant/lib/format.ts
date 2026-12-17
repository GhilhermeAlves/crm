import { format, parseISO } from "date-fns";
import { ptBR } from "date-fns/locale";
import { ROUTES } from "@/lib/constants";

const brl = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
const brlPrecise = new Intl.NumberFormat("pt-BR", {
  style: "currency",
  currency: "BRL",
  minimumFractionDigits: 4,
  maximumFractionDigits: 4,
});

/** Espaço comum no lugar do fixo, para o texto quebrar linha normalmente. */
const plain = (text: string) => text.replace(/ /g, " ");

export const money = (value: number | null | undefined) =>
  value == null ? "—" : plain(brl.format(value));

/** Custo de uma resposta: centavos não bastam (R$ 0,0787). */
export const cost = (value: number) => plain(brlPrecise.format(value));

/** "quarta-feira, 16 de dezembro" */
export const longDate = (iso: string) =>
  format(parseISO(iso), "EEEE, d 'de' MMMM", { locale: ptBR });

export const dateTime = (iso: string) => format(parseISO(iso), "dd/MM/yyyy, HH:mm");

/** "10 a 16 de dezembro"; repete o mês só quando muda e mostra o ano só quando não é o atual. */
export function dateRange(fromIso: string, toIso: string, today = new Date()): string {
  const from = parseISO(fromIso);
  const to = parseISO(toIso);
  const year = to.getFullYear() === today.getFullYear() ? "" : ` de ${to.getFullYear()}`;
  const end = format(to, "d 'de' MMMM", { locale: ptBR }) + year;
  if (fromIso === toIso) return end;
  const sameMonth = fromIso.slice(0, 7) === toIso.slice(0, 7);
  return `${format(from, sameMonth ? "d" : "d 'de' MMMM", { locale: ptBR })} a ${end}`;
}

/** Abre a conversa com a pergunta já escrita; quem envia é a pessoa. */
export const askRoute = (question: string) =>
  `${ROUTES.ASSISTANT}?pergunta=${encodeURIComponent(question)}`;
