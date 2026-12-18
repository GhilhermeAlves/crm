/**
 * Aviso de sessão encerrada no servidor (limite de 4h, revogação, etc.).
 *
 * O client HTTP avisa aqui quando a renovação falha. Se alguma tela protegida
 * registrou um tratador (o modal de "faça login novamente"), ele decide o que
 * mostrar; senão, quem chamou segue com o redirecionamento direto ao login.
 */
type SessionEndedHandler = () => void;

/** Tratadores que mostram o aviso (contam como "tratado"). */
const handlers = new Set<SessionEndedHandler>();
/** Ouvintes que só reagem (ex.: parar a contagem de inatividade). */
const listeners = new Set<SessionEndedHandler>();

/**
 * Registra quem reage ao fim da sessão; devolve a função que desfaz o registro.
 * Com {@code passive}, só escuta: não conta como quem mostra o aviso.
 */
export function onSessionEnded(
  handler: SessionEndedHandler,
  options: { passive?: boolean } = {},
): () => void {
  const target = options.passive ? listeners : handlers;
  target.add(handler);
  return () => {
    target.delete(handler);
  };
}

/** Avisa o fim da sessão. Devolve true se algum tratador mostrou o aviso. */
export function notifySessionEnded(): boolean {
  if (handlers.size === 0) return false;
  listeners.forEach((listener) => listener());
  handlers.forEach((handler) => handler());
  return true;
}
