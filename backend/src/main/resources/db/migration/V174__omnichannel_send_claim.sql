-- V174__omnichannel_send_claim.sql
-- Envio pela fila (etapa A2): reserva de envio e recuperação de mensagens presas.
-- Só aditiva: uma coluna nula, um índice parcial e uma função.

-- Momento em que um consumidor reservou a mensagem. Reservada, ela nunca é
-- enviada de novo sozinha, mesmo com evento repetido na fila.
ALTER TABLE omnichannel_messages ADD COLUMN send_claimed_at TIMESTAMP;

CREATE INDEX idx_omnichannel_messages_pending
    ON omnichannel_messages (conversation_id, created_at)
    WHERE status = 'PENDING';

-- Mensagens presas de TODAS as empresas (job sem contexto de empresa, padrão V073).
-- Os limites de tempo vêm da aplicação, no mesmo relógio que grava as colunas.
-- Follow-up ainda não reservado fica de fora: o agendador dele já o republica.
CREATE OR REPLACE FUNCTION app.omnichannel_stuck_messages(
    p_unclaimed_before TIMESTAMP, p_claimed_before TIMESTAMP, p_limit INT)
RETURNS TABLE(message_id UUID, company_id UUID, updated_at TIMESTAMP, send_claimed_at TIMESTAMP)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT m.id, m.company_id, m.updated_at, m.send_claimed_at
      FROM omnichannel_messages m
     WHERE m.status = 'PENDING'
       AND m.direction = 'OUTBOUND'
       AND (m.send_claimed_at < p_claimed_before
            OR (m.send_claimed_at IS NULL
                AND m.updated_at < p_unclaimed_before
                AND NOT EXISTS (SELECT 1 FROM followups f
                                 WHERE f.id = m.client_message_id AND f.company_id = m.company_id)))
     ORDER BY m.updated_at
     LIMIT p_limit;
$$;

REVOKE ALL ON FUNCTION app.omnichannel_stuck_messages(TIMESTAMP, TIMESTAMP, INT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.omnichannel_stuck_messages(TIMESTAMP, TIMESTAMP, INT) TO crm_app;
