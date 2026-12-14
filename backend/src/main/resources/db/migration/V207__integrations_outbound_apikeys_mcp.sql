-- Conexões, Fase 3: avisos de saída (webhooks), chaves de API (dx_live_) e servidor MCP.
-- Todas as tabelas: RLS FORCE com tenant_isolation_policy e GRANT para crm_app.
-- Só cria objetos novos: nenhuma coluna existente é alterada ou removida.

-- ---------------------------------------------------------------------------
-- Enviar avisos: o CRM chama o endereço do cliente quando algo acontece.
-- ---------------------------------------------------------------------------
CREATE TABLE integration_outbound_webhooks (
    id                       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id               UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    url                      VARCHAR(2000) NOT NULL,
    -- Vazio = todos os números, inclusive os cadastrados depois.
    channel_ids              UUID[] NOT NULL DEFAULT '{}',
    description              VARCHAR(255),
    -- pipeline_id, stage_id, tag_id, assignee_id: todos os preenchidos precisam bater (E).
    filters                  JSONB NOT NULL DEFAULT '{}'::jsonb,
    events                   TEXT[] NOT NULL DEFAULT '{}',
    signing_secret_encrypted TEXT NOT NULL,
    active                   BOOLEAN NOT NULL DEFAULT TRUE,
    created_by               UUID,
    created_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at               TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_integration_outbound_company ON integration_outbound_webhooks (company_id) WHERE active;

ALTER TABLE integration_outbound_webhooks ENABLE ROW LEVEL SECURITY;
ALTER TABLE integration_outbound_webhooks FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON integration_outbound_webhooks
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON integration_outbound_webhooks TO crm_app;

-- ---------------------------------------------------------------------------
-- Chaves de API: guardamos só o SHA-256; a chave inteira aparece uma vez.
-- created_by: as ações da chave ficam no nome de quem a criou.
-- ---------------------------------------------------------------------------
CREATE TABLE company_api_keys (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id    UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    name          VARCHAR(120) NOT NULL,
    key_prefix    VARCHAR(24) NOT NULL,
    key_hash      VARCHAR(64) NOT NULL UNIQUE,
    scopes        TEXT[] NOT NULL DEFAULT '{}',
    created_by    UUID NOT NULL,
    last_used_at  TIMESTAMPTZ,
    revoked_at    TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_company_api_keys_company ON company_api_keys (company_id);

ALTER TABLE company_api_keys ENABLE ROW LEVEL SECURITY;
ALTER TABLE company_api_keys FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON company_api_keys
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE ON company_api_keys TO crm_app;

-- ---------------------------------------------------------------------------
-- Servidor MCP por empresa (desligado por padrão).
-- ---------------------------------------------------------------------------
CREATE TABLE company_mcp_settings (
    company_id     UUID PRIMARY KEY REFERENCES companies (id) ON DELETE CASCADE,
    enabled        BOOLEAN NOT NULL DEFAULT FALSE,
    enabled_tools  TEXT[] NOT NULL DEFAULT '{}',
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE company_mcp_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE company_mcp_settings FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON company_mcp_settings
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE ON company_mcp_settings TO crm_app;

-- ---------------------------------------------------------------------------
-- Antes de existir sessão, a requisição só tem a chave: esta função acha a
-- empresa pelo hash. Devolve só chaves não revogadas.
-- ---------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION app.resolve_api_key_company(p_key_hash TEXT)
RETURNS TABLE (key_id UUID, company_id UUID, created_by UUID, scopes TEXT[])
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    RETURN QUERY
    SELECT k.id, k.company_id, k.created_by, k.scopes
      FROM company_api_keys k
     WHERE k.key_hash = p_key_hash
       AND k.revoked_at IS NULL
     LIMIT 1;
END $$;

REVOKE ALL ON FUNCTION app.resolve_api_key_company(TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.resolve_api_key_company(TEXT) TO crm_app;
