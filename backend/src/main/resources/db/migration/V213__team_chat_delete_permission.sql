-- V213__team_chat_delete_permission.sql
-- Apagar uma conversa do chat interno (para todos os participantes) exige permissão própria.
INSERT INTO permissions (name, description, module, resource, action) VALUES
    ('team-chat:delete', 'Delete internal team chat conversations', 'omnichannel', 'team-chat', 'delete')
ON CONFLICT (name) DO NOTHING;

-- Empresas existentes; as novas são cobertas pelo RoleSeedService.
DO $$
DECLARE c RECORD;
BEGIN
    FOR c IN SELECT id FROM companies LOOP
        PERFORM set_config('app.current_company_id', c.id::text, false);
        INSERT INTO role_permissions (role_id, permission_id)
        SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
        WHERE p.name = 'team-chat:delete'
          AND r.name IN ('SUPER_ADMIN', 'CRM_ADMIN', 'ADMIN')
        ON CONFLICT (role_id, permission_id) DO NOTHING;
    END LOOP;
    PERFORM set_config('app.current_company_id', NULL::text, false);
END $$;
