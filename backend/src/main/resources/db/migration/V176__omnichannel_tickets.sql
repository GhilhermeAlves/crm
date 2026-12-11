-- V176__omnichannel_tickets.sql
-- Protocolo: cada ciclo de atendimento (aberto -> finalizado) dentro de uma conversa.

-- Motivos de finalização. Os iniciais são criados pela aplicação na primeira consulta da
-- empresa; remover só desativa, por isso empresa sem nenhuma linha = nunca usou.
CREATE TABLE omnichannel_close_reasons (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id  UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    name        VARCHAR(80) NOT NULL,
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uq_omnichannel_close_reasons_name ON omnichannel_close_reasons (company_id, LOWER(name));

-- Último número de protocolo de cada empresa.
CREATE TABLE omnichannel_ticket_counters (
    company_id   UUID PRIMARY KEY REFERENCES companies (id) ON DELETE CASCADE,
    last_number  BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE omnichannel_tickets (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id         UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    conversation_id    UUID NOT NULL REFERENCES omnichannel_conversations (id) ON DELETE CASCADE,
    number             BIGINT NOT NULL,
    opened_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    closed_at          TIMESTAMP,
    close_reason_id    UUID REFERENCES omnichannel_close_reasons (id) ON DELETE SET NULL,
    -- Nome na hora de finalizar: renomear o motivo não muda o histórico.
    close_reason_name  VARCHAR(80),
    close_note         VARCHAR(500),
    closed_by          UUID REFERENCES users (id) ON DELETE SET NULL,
    closed_by_name     VARCHAR(160)
);
CREATE UNIQUE INDEX uq_omnichannel_tickets_number ON omnichannel_tickets (company_id, number);
CREATE UNIQUE INDEX uq_omnichannel_tickets_open ON omnichannel_tickets (conversation_id) WHERE closed_at IS NULL;
CREATE INDEX idx_omnichannel_tickets_conversation ON omnichannel_tickets (conversation_id, opened_at DESC);
CREATE INDEX idx_omnichannel_tickets_closed ON omnichannel_tickets (company_id, closed_at);

-- Protocolo para as conversas que já estão abertas (grupos não têm protocolo).
DO $$
DECLARE c RECORD;
BEGIN
    FOR c IN SELECT id FROM companies LOOP
        PERFORM set_config('app.current_company_id', c.id::text, true);

        INSERT INTO omnichannel_tickets (company_id, conversation_id, number, opened_at)
        SELECT cv.company_id, cv.id, ROW_NUMBER() OVER (ORDER BY cv.created_at, cv.id), cv.created_at
          FROM omnichannel_conversations cv
         WHERE cv.company_id = c.id AND cv.status = 'OPEN' AND NOT cv.is_group;

        INSERT INTO omnichannel_ticket_counters (company_id, last_number)
        SELECT c.id, COALESCE(MAX(number), 0) FROM omnichannel_tickets WHERE company_id = c.id;
    END LOOP;
    PERFORM set_config('app.current_company_id', '', true);
END $$;

DO $$
DECLARE t TEXT;
BEGIN
    FOREACH t IN ARRAY ARRAY['omnichannel_close_reasons', 'omnichannel_ticket_counters', 'omnichannel_tickets'] LOOP
        EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', t);
        EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t);
        EXECUTE format('CREATE POLICY tenant_isolation_policy ON %I USING (company_id = app.current_tenant_id()) '
                       'WITH CHECK (company_id = app.current_tenant_id())', t);
        EXECUTE format('GRANT SELECT, INSERT, UPDATE, DELETE ON %I TO crm_app', t);
    END LOOP;
END $$;
