/** Limite do campo title no backend (BudgetRequest). */
const MAX_LENGTH = 160;

/** Nome do orçamento pelos procedimentos: "Implante", "Implante e Coroa", "Implante e mais 2". */
export function budgetName(procedureNames: string[]): string {
  const names = Array.from(new Set(procedureNames.map((name) => name.trim()).filter(Boolean)));
  if (names.length === 0) return "";
  const [first, second] = names;
  const suffix =
    names.length === 1 ? "" : names.length === 2 ? ` e ${second}` : ` e mais ${names.length - 1}`;
  const full = first + suffix;
  if (full.length <= MAX_LENGTH) return full;
  // Nomes muito longos: com dois, corta no fim; com mais, preserva a contagem.
  return names.length > 2
    ? `${first.slice(0, MAX_LENGTH - suffix.length - 1)}…${suffix}`
    : `${full.slice(0, MAX_LENGTH - 1)}…`;
}
