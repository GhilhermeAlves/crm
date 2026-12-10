-- V181__contact_profiles.sql
-- Ficha de relacionamento do cliente. Sem linha, vale o padrão: autorização não informada e sem carteira.
CREATE TABLE contact_profiles (
    contact_id           UUID PRIMARY KEY REFERENCES contacts (id) ON DELETE CASCADE,
    company_id           UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    messaging_consent    VARCHAR(10) NOT NULL DEFAULT 'UNKNOWN'
        CONSTRAINT ck_contact_profiles_consent CHECK (messaging_consent IN ('UNKNOWN', 'GRANTED', 'DENIED')),
    -- Carteira: setor e responsável do próximo protocolo.
    default_queue_id     UUID REFERENCES omnichannel_queues (id) ON DELETE SET NULL,
    default_assignee_id  UUID REFERENCES users (id) ON DELETE SET NULL,
    preferred_phone      VARCHAR(30),
    updated_at           TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_contact_profiles_denied ON contact_profiles (company_id) WHERE messaging_consent = 'DENIED';

-- Quem mudou a autorização e quando. Nunca é alterado.
CREATE TABLE contact_consent_events (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id  UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    contact_id  UUID NOT NULL REFERENCES contacts (id) ON DELETE CASCADE,
    consent     VARCHAR(10) NOT NULL,
    actor_id    UUID REFERENCES users (id) ON DELETE SET NULL,
    actor_name  VARCHAR(160),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_contact_consent_events_contact ON contact_consent_events (contact_id, created_at DESC);

ALTER TABLE contact_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE contact_profiles FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON contact_profiles
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON contact_profiles TO crm_app;

ALTER TABLE contact_consent_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE contact_consent_events FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON contact_consent_events
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT ON contact_consent_events TO crm_app;

-- Etiquetas (V015): já tinham tabela e RLS, mas nenhuma tela gravava nelas.
CREATE INDEX idx_contact_tags_tag_id ON contact_tags (tag_id);
GRANT SELECT, INSERT, UPDATE, DELETE ON tags TO crm_app;
GRANT SELECT, INSERT, DELETE ON contact_tags TO crm_app;
