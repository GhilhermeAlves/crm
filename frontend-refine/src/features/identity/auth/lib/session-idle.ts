/**
 * Inatividade da sessão (LGPD: computador esquecido ligado): ao completar 1h
 * sem uso, o CRM pergunta se a pessoa quer continuar conectada, com 1 minuto de
 * contagem regressiva. Sem resposta, a sessão é encerrada e o próximo acesso
 * começa por um login novo.
 *
 * A última atividade fica no localStorage para valer entre abas: quem usa o
 * CRM numa aba mantém as outras conectadas.
 */

/** Tempo máximo sem atividade; ao atingi-lo, o aviso aparece. */
export const SESSION_IDLE_LIMIT_MS = 60 * 60 * 1000;

/** Contagem regressiva do aviso, depois do limite, até encerrar a sessão. */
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
  const remaining = lastActivity + limitMs + warningMs - now;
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

/**
 * Fundo dos avisos de sessão: tela esfumaçada (desfocada e levemente escura)
 * com o modal por cima — a tela continua aparecendo, mas os dados de pacientes
 * não ficam legíveis (LGPD).
 */
export const SESSION_PRIVACY_OVERLAY = "bg-black/40 backdrop-blur-md";

/** Caminho do login que volta para a tela atual depois de entrar. */
export function loginPathForCurrentPage(): string {
  const current = `${window.location.pathname}${window.location.search}`;
  return `/login?redirect=${encodeURIComponent(current)}`;
}
