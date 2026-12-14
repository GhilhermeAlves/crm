-- V206__integrations_inbound_outbound_http.sql
-- Módulo Conexões (Fase 2): receber dados (links públicos), consultar sistemas
-- externos (conexões HTTP) e histórico unificado das execuções.
-- Todas as tabelas: RLS FORCE com tenant_isolation_policy e GRANT para crm_app.

-- ---------------------------------------------------------------------------
-- Receber dados: link público POST /api/v1/public/flow-webhooks/{token}.
-- Só o hash SHA-256 do token é guardado; o prefixo ajuda a reconhecer o link.
-- ---------------------------------------------------------------------------
CREATE TABLE integration_inbound_webhooks (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id      UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    name            VARCHAR(120) NOT NULL,
    token_hash      CHAR(64) NOT NULL UNIQUE,
    token_prefix    VARCHAR(16) NOT NULL,
    status          VARCHAR(10) NOT NULL DEFAULT 'ACTIVE',
    -- Último corpo recebido (amostra para montar o mapeamento na tela).
    sample_payload  JSONB,
    sample_received_at TIMESTAMP,
    -- {"phone": "$.cliente.telefone", "name": "$.cliente.nome", "variables": {"pedido": "$.id"}}
    field_mapping   JSONB NOT NULL DEFAULT '{}'::jsonb,
    flow_id         UUID REFERENCES omnichannel_flows (id) ON DELETE SET NULL,
    created_by      UUID REFERENCES users (id) ON DELETE SET NULL,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_integration_inbound_status CHECK (status IN ('ACTIVE', 'PAUSED'))
);
CREATE INDEX idx_integration_inbound_company ON integration_inbound_webhooks (company_id);

ALTER TABLE integration_inbound_webhooks ENABLE ROW LEVEL SECURITY;
ALTER TABLE integration_inbound_webhooks FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON integration_inbound_webhooks
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON integration_inbound_webhooks TO crm_app;

-- ---------------------------------------------------------------------------
-- Conexões HTTP reutilizáveis ("Consultar sistema" e passo HTTP_REQUEST).
-- Autenticação e cabeçalhos ficam cifrados (TenantSecretCipher, "v1:...").
-- ---------------------------------------------------------------------------
CREATE TABLE integration_external_connections (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id           UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    name                 VARCHAR(120) NOT NULL,
    method               VARCHAR(7) NOT NULL DEFAULT 'GET',
    url                  VARCHAR(2000) NOT NULL,
    query_params         JSONB NOT NULL DEFAULT '{}'::jsonb,
    encrypted_auth       TEXT,
    encrypted_headers    TEXT,
    body_template        TEXT,
    show_in_conversation BOOLEAN NOT NULL DEFAULT FALSE,
    created_by           UUID REFERENCES users (id) ON DELETE SET NULL,
    created_at           TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at           TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_integration_connection_method
        CHECK (method IN ('GET', 'POST', 'PUT', 'PATCH', 'DELETE'))
);
CREATE INDEX idx_integration_connections_company ON integration_external_connections (company_id);

ALTER TABLE integration_external_connections ENABLE ROW LEVEL SECURITY;
ALTER TABLE integration_external_connections FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON integration_external_connections
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON integration_external_connections TO crm_app;

-- ---------------------------------------------------------------------------
-- Histórico unificado. INBOUND_PARTNER nunca guarda texto de mensagem (o
-- payload é sanitizado antes de gravar). Expurgo diário: 30 dias (OUTBOUND)
-- e 7 dias (INBOUND_PARTNER).
-- ---------------------------------------------------------------------------
CREATE TABLE integration_execution_logs (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id   UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    direction    VARCHAR(16) NOT NULL,
    -- Nome da conexão/link e o alvo (URL sem query ou id do link).
    source_id    UUID,
    source_name  VARCHAR(120),
    target       VARCHAR(2000),
    http_status  INT,
    success      BOOLEAN NOT NULL DEFAULT FALSE,
    duration_ms  INT,
    error        VARCHAR(500),
    payload      JSONB,
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_integration_log_direction CHECK (direction IN ('OUTBOUND', 'INBOUND_PARTNER'))
);
CREATE INDEX idx_integration_logs_company_created ON integration_execution_logs (company_id, created_at DESC);
CREATE INDEX idx_integration_logs_purge ON integration_execution_logs (direction, created_at);

ALTER TABLE integration_execution_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE integration_execution_logs FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON integration_execution_logs
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, DELETE ON integration_execution_logs TO crm_app;

-- Variáveis da execução do fluxo ({{variavel.*}}), preenchidas pelo passo HTTP_REQUEST
-- e pelo link de receber dados.
ALTER TABLE omnichannel_flow_runs ADD COLUMN variables JSONB NOT NULL DEFAULT '{}'::jsonb;

-- ---------------------------------------------------------------------------
-- O link público não tem sessão: resolve a empresa pelo hash do token, como
-- app.resolve_channel_company (SECURITY DEFINER só para este mapeamento).
-- ---------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION app.resolve_inbound_webhook_company(p_token TEXT)
RETURNS UUID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_company UUID;
BEGIN
    SELECT company_id INTO v_company
    FROM integration_inbound_webhooks
    WHERE token_hash = encode(sha256(convert_to(p_token, 'UTF8')), 'hex')
    LIMIT 1;
    RETURN v_company;
END $$;

REVOKE ALL ON FUNCTION app.resolve_inbound_webhook_company(TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.resolve_inbound_webhook_company(TEXT) TO crm_app;

-- Expurgo diário do histórico: roda para todas as empresas sem abrir o RLS ao app.
CREATE OR REPLACE FUNCTION app.purge_integration_execution_logs(p_outbound_days INT, p_inbound_days INT)
RETURNS INT
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_deleted INT;
BEGIN
    DELETE FROM integration_execution_logs
    WHERE (direction = 'OUTBOUND' AND created_at < CURRENT_TIMESTAMP - make_interval(days => p_outbound_days))
       OR (direction = 'INBOUND_PARTNER' AND created_at < CURRENT_TIMESTAMP - make_interval(days => p_inbound_days));
    GET DIAGNOSTICS v_deleted = ROW_COUNT;
    RETURN v_deleted;
END $$;

REVOKE ALL ON FUNCTION app.purge_integration_execution_logs(INT, INT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.purge_integration_execution_logs(INT, INT) TO crm_app;
