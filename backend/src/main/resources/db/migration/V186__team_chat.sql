-- V186__team_chat.sql
-- Chat interno da equipe: conversas diretas e grupos. Não tem ligação com os canais, então nada
-- daqui chega a um cliente.
CREATE TABLE team_chats (
    id           UUID PRIMARY KEY,
    company_id   UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    kind         VARCHAR(10) NOT NULL CONSTRAINT ck_team_chats_kind CHECK (kind IN ('DIRECT', 'GROUP')),
    name         VARCHAR(80),
    -- As duas pessoas da conversa direta, em ordem: impede duas conversas para o mesmo par.
    direct_key   VARCHAR(73),
    created_by   UUID REFERENCES users (id) ON DELETE SET NULL,
    created_at   TIMESTAMP NOT NULL,
    CONSTRAINT uq_team_chats_direct UNIQUE (company_id, direct_key)
);

CREATE TABLE team_chat_members (
    chat_id        UUID NOT NULL REFERENCES team_chats (id) ON DELETE CASCADE,
    user_id        UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    company_id     UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    joined_at      TIMESTAMP NOT NULL,
    -- Última mensagem lida (team_chat_messages.seq).
    last_read_seq  BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (chat_id, user_id)
);
CREATE INDEX idx_team_chat_members_user ON team_chat_members (company_id, user_id);

CREATE TABLE team_chat_messages (
    id           UUID PRIMARY KEY,
    seq          BIGINT GENERATED ALWAYS AS IDENTITY,
    company_id   UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    chat_id      UUID NOT NULL REFERENCES team_chats (id) ON DELETE CASCADE,
    author_id    UUID REFERENCES users (id) ON DELETE SET NULL,
    author_name  VARCHAR(200) NOT NULL,
    body         TEXT NOT NULL,
    created_at   TIMESTAMP NOT NULL
);
CREATE INDEX idx_team_chat_messages_chat ON team_chat_messages (chat_id, seq DESC);

ALTER TABLE team_chats ENABLE ROW LEVEL SECURITY;
ALTER TABLE team_chats FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON team_chats
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON team_chats TO crm_app;

ALTER TABLE team_chat_members ENABLE ROW LEVEL SECURITY;
ALTER TABLE team_chat_members FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON team_chat_members
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON team_chat_members TO crm_app;

ALTER TABLE team_chat_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE team_chat_messages FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON team_chat_messages
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON team_chat_messages TO crm_app;

INSERT INTO permissions (name, description, module, resource, action) VALUES
    ('team-chat:use', 'Use the internal team chat', 'omnichannel', 'team-chat', 'use')
ON CONFLICT (name) DO NOTHING;

-- Empresas existentes; as novas são cobertas pelo RoleSeedService.
DO $$
DECLARE c RECORD;
BEGIN
    FOR c IN SELECT id FROM companies LOOP
        PERFORM set_config('app.current_company_id', c.id::text, false);
        INSERT INTO role_permissions (role_id, permission_id)
        SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
        WHERE p.name = 'team-chat:use'
          AND r.name IN ('SUPER_ADMIN', 'CRM_ADMIN', 'ADMIN', 'MANAGER', 'AGENT', 'VIEWER')
        ON CONFLICT (role_id, permission_id) DO NOTHING;
    END LOOP;
    PERFORM set_config('app.current_company_id', NULL::text, false);
END $$;
