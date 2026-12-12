-- V192__omnichannel_pinned_conversations.sql
-- Conversas fixadas no topo da lista. Cada atendente fixa as suas: não muda a lista dos outros.
CREATE TABLE omnichannel_pinned_conversations (
    company_id      UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    user_id         UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    conversation_id UUID NOT NULL REFERENCES omnichannel_conversations (id) ON DELETE CASCADE,
    pinned_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, conversation_id)
);
CREATE INDEX idx_omnichannel_pinned_conversation ON omnichannel_pinned_conversations (conversation_id);
CREATE INDEX idx_omnichannel_pinned_company ON omnichannel_pinned_conversations (company_id);

ALTER TABLE omnichannel_pinned_conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE omnichannel_pinned_conversations FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON omnichannel_pinned_conversations
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON omnichannel_pinned_conversations TO crm_app;
