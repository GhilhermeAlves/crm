/**
 * Inatividade da sessão: depois de 1h sem uso o CRM pergunta se a pessoa quer
 * continuar conectada, com 1 minuto de contagem regressiva. Sem resposta, a
 * sessão é encerrada e o próximo acesso começa por um login novo.
 *
 * A última atividade fica no localStorage para valer entre abas: quem usa o
 * CRM numa aba mantém as outras conectadas.
 */

/** Tempo total sem atividade até a sessão ser encerrada. */
export const SESSION_IDLE_LIMIT_MS = 60 * 60 * 1000;

/** Duração da contagem regressiva do aviso, antes do limite. */
export const SESSION_IDLE_WARNING_MS = 60 * 1000;

/** Chave do localStorage com o instante (ms) da última atividade. */
export const LAST_ACTIVITY_KEY = "crm:last-activity";

export type IdlePhase =
  { phase: "active" } | { phase: "warning"; secondsLeft: number } | { phase: "expired" };

/** Fase da sessão a partir da última atividade e do instante atual. */
export function resolveIdlePhase(
  lastActivity: number,
  now: number,
  limitMs: number = SESSION_IDLE_LIMIT_MS,
  warningMs: number = SESSION_IDLE_WARNING_MS,
): IdlePhase {
  const remaining = lastActivity + limitMs - now;
  if (remaining <= 0) return { phase: "expired" };
  if (remaining <= warningMs) {
    return { phase: "warning", secondsLeft: Math.ceil(remaining / 1000) };
  }
  return { phase: "active" };
}

/** Lê a última atividade gravada; null quando ausente ou inválida. */
export function parseLastActivity(raw: string | null): number | null {
  if (!raw) return null;
  const value = Number(raw);
  return Number.isFinite(value) && value > 0 ? value : null;
}
