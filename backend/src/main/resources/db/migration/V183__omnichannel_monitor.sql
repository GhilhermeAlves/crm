-- V183__omnichannel_monitor.sql
-- Painel ao vivo: quem está com o CRM aberto (ou em pausa) e a permissão de ver o painel.
CREATE TABLE agent_presence (
    company_id    UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    user_id       UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- A pessoa pediu pausa; continua valendo até ela voltar.
    paused        BOOLEAN NOT NULL DEFAULT FALSE,
    -- Último sinal da tela; sem sinal recente, conta como desconectada.
    last_seen_at  TIMESTAMP NOT NULL,
    PRIMARY KEY (company_id, user_id)
);
ALTER TABLE agent_presence ENABLE ROW LEVEL SECURITY;
ALTER TABLE agent_presence FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON agent_presence
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON agent_presence TO crm_app;

CREATE INDEX idx_omnichannel_tickets_opened ON omnichannel_tickets (company_id, opened_at DESC);

INSERT INTO permissions (name, description, module, resource, action) VALUES
    ('omnichannel:monitor', 'View the live service dashboard', 'omnichannel', 'monitor', 'read')
ON CONFLICT (name) DO NOTHING;

-- Empresas existentes; as novas são cobertas pelo RoleSeedService.
DO $$
DECLARE c RECORD;
BEGIN
    FOR c IN SELECT id FROM companies LOOP
        PERFORM set_config('app.current_company_id', c.id::text, false);
        INSERT INTO role_permissions (role_id, permission_id)
        SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
        WHERE p.name = 'omnichannel:monitor'
          AND r.name IN ('SUPER_ADMIN', 'CRM_ADMIN', 'ADMIN', 'MANAGER')
        ON CONFLICT (role_id, permission_id) DO NOTHING;
    END LOOP;
    PERFORM set_config('app.current_company_id', NULL::text, false);
END $$;
