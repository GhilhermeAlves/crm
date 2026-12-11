-- V175__omnichannel_conversation_events.sql
-- Registro do que aconteceu na conversa (quem aceitou, encaminhou, finalizou…). Só se acrescenta.
CREATE TABLE omnichannel_conversation_events (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id       UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    conversation_id  UUID NOT NULL REFERENCES omnichannel_conversations (id) ON DELETE CASCADE,
    type             VARCHAR(30) NOT NULL,
    -- Sem autor = o próprio sistema. O nome fica gravado para o registro sobreviver ao usuário.
    actor_id         UUID REFERENCES users (id) ON DELETE SET NULL,
    actor_name       VARCHAR(160),
    detail           VARCHAR(255),
    created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_omnichannel_conversation_events
    ON omnichannel_conversation_events (conversation_id, created_at DESC);

ALTER TABLE omnichannel_conversation_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE omnichannel_conversation_events FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON omnichannel_conversation_events
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

GRANT SELECT, INSERT, UPDATE, DELETE ON omnichannel_conversation_events TO crm_app;
