-- V204__company_ai_credentials.sql
-- Chave da OpenAI por empresa. Cada cliente cadastra a própria chave no CRM
-- (cifrada com AES-256-GCM pelo backend; a chave nunca volta ao navegador).
-- Sem chave própria, a empresa só usa a chave da plataforma (.env) quando o
-- dono do CRM libera (platform_key_allowed). As empresas que já existem são do
-- dono e continuam usando a chave da plataforma.

CREATE TABLE company_ai_credentials (
    company_id            UUID PRIMARY KEY REFERENCES companies (id) ON DELETE CASCADE,
    provider              VARCHAR(20) NOT NULL DEFAULT 'OPENAI'
        CONSTRAINT chk_company_ai_credentials_provider CHECK (provider IN ('OPENAI')),
    api_key_encrypted     TEXT,
    key_last4             VARCHAR(8),
    validated_at          TIMESTAMPTZ,
    platform_key_allowed  BOOLEAN NOT NULL DEFAULT FALSE,
    updated_by            UUID,
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE company_ai_credentials ENABLE ROW LEVEL SECURITY;
ALTER TABLE company_ai_credentials FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON company_ai_credentials
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

GRANT SELECT, INSERT, UPDATE, DELETE ON company_ai_credentials TO crm_app;

-- Empresas atuais (do dono do CRM) seguem com a chave da plataforma.
DO $$
DECLARE
    c RECORD;
BEGIN
    FOR c IN SELECT id FROM companies LOOP
        PERFORM set_config('app.current_company_id', c.id::text, true);
        INSERT INTO company_ai_credentials (company_id, platform_key_allowed)
        VALUES (c.id, TRUE)
        ON CONFLICT (company_id) DO NOTHING;
    END LOOP;
END $$;
