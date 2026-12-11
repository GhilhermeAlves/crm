-- V178__omnichannel_notes_and_quick_replies.sql
-- Anotação da equipe: tabela própria, fora de omnichannel_messages, para nunca ser
-- enviada ao cliente nem entrar no histórico lido pela IA.
CREATE TABLE omnichannel_conversation_notes (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id       UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    conversation_id  UUID NOT NULL REFERENCES omnichannel_conversations (id) ON DELETE CASCADE,
    body             VARCHAR(2000) NOT NULL,
    author_id        UUID REFERENCES users (id) ON DELETE SET NULL,
    author_name      VARCHAR(160),
    created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_omnichannel_conversation_notes
    ON omnichannel_conversation_notes (conversation_id, created_at DESC);

-- Atalhos de mensagem da empresa. O atalho é gravado em minúsculas e sem a barra.
CREATE TABLE omnichannel_quick_replies (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id  UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    shortcut    VARCHAR(30) NOT NULL,
    body        VARCHAR(2000) NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_omnichannel_quick_replies UNIQUE (company_id, shortcut)
);

DO $$
DECLARE t TEXT;
BEGIN
    FOREACH t IN ARRAY ARRAY['omnichannel_conversation_notes', 'omnichannel_quick_replies'] LOOP
        EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', t);
        EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t);
        EXECUTE format('CREATE POLICY tenant_isolation_policy ON %I USING (company_id = app.current_tenant_id()) '
                       'WITH CHECK (company_id = app.current_tenant_id())', t);
        EXECUTE format('GRANT SELECT, INSERT, UPDATE, DELETE ON %I TO crm_app', t);
    END LOOP;
END $$;
