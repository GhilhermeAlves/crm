import type { QuickReply } from "../types/omnichannel.types";

export type QuickReplyVariables = { name: string; phone: string };

/**
 * Troca {{nome}} (primeiro nome) e {{telefone}}. Sem nome, a variável some junto com o
 * espaço antes dela ("Olá {{nome}}, tudo bem?" vira "Olá, tudo bem?").
 */
export function fillVariables(body: string, { name, phone }: QuickReplyVariables): string {
  const firstName = name.trim().split(/\s+/)[0] ?? "";
  return body
    .replace(/(\s*)\{\{\s*nome\s*\}\}/gi, (_, space: string) =>
      firstName ? space + firstName : "",
    )
    .replace(/\{\{\s*telefone\s*\}\}/gi, () => phone)
    .trim();
}

const fold = (text: string) =>
  text
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase();

/**
 * Atalhos para o que foi digitado, ou null quando o campo não é uma busca por atalho:
 * só vale com a barra no início e sem espaço depois dela.
 */
export function matchQuickReplies(input: string, replies: QuickReply[]): QuickReply[] | null {
  const term = /^\/(\S*)$/.exec(input)?.[1];
  if (term === undefined) return null;
  const q = fold(term);
  const starts = replies.filter((r) => fold(r.shortcut).startsWith(q));
  const contains = replies.filter(
    (r) => !starts.includes(r) && (fold(r.shortcut).includes(q) || fold(r.body).includes(q)),
  );
  return [...starts, ...contains];
}
