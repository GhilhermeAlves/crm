-- V180__omnichannel_scheduled_messages.sql
-- Mensagens programadas. A janela de 24h não precisa de coluna: sai da última mensagem recebida.
CREATE TABLE omnichannel_scheduled_messages (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id       UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    conversation_id  UUID NOT NULL REFERENCES omnichannel_conversations (id) ON DELETE CASCADE,
    body             TEXT NOT NULL,
    -- ONCE, DAILY, WEEKLY, MONTHLY
    recurrence       VARCHAR(10) NOT NULL,
    -- Se cair em feriado: SEND, NEXT_WORKDAY ou SKIP
    holiday_rule     VARCHAR(15) NOT NULL,
    -- Âncora: a ocorrência N é sempre contada daqui (dia 31 volta a ser 31 depois de fevereiro).
    start_at         TIMESTAMP NOT NULL,
    occurrence       INT NOT NULL DEFAULT 0,
    next_run_at      TIMESTAMP,
    -- ACTIVE, DONE, CANCELED, FAILED
    status           VARCHAR(10) NOT NULL DEFAULT 'ACTIVE',
    last_run_at      TIMESTAMP,
    last_error       VARCHAR(255),
    created_by       UUID REFERENCES users (id) ON DELETE SET NULL,
    created_by_name  VARCHAR(255),
    created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_omnichannel_scheduled_conversation ON omnichannel_scheduled_messages (company_id, conversation_id);
CREATE INDEX idx_omnichannel_scheduled_due ON omnichannel_scheduled_messages (next_run_at) WHERE status = 'ACTIVE';

ALTER TABLE omnichannel_scheduled_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE omnichannel_scheduled_messages FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON omnichannel_scheduled_messages
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON omnichannel_scheduled_messages TO crm_app;

-- Mensagens na hora de sair, de TODAS as empresas (job sem contexto de empresa, padrão V073).
CREATE OR REPLACE FUNCTION app.omnichannel_due_schedules(p_now TIMESTAMP, p_limit INT)
RETURNS TABLE(id UUID, company_id UUID)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT s.id, s.company_id
      FROM omnichannel_scheduled_messages s
     WHERE s.status = 'ACTIVE' AND s.next_run_at <= p_now
     ORDER BY s.next_run_at
     LIMIT p_limit;
$$;
REVOKE ALL ON FUNCTION app.omnichannel_due_schedules(TIMESTAMP, INT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.omnichannel_due_schedules(TIMESTAMP, INT) TO crm_app;
