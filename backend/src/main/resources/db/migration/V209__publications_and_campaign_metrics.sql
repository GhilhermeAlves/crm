-- V209__publications_and_campaign_metrics.sql
-- Módulo de Publicações (Meta social) + suporte a métricas de campanhas.
-- Social publishing plugável (SocialPublisherPort/adapters) com RLS FORCE.

ALTER TABLE campaigns ADD COLUMN IF NOT EXISTS cost_cents BIGINT NOT NULL DEFAULT 0;

CREATE TABLE publications (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id          UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    title               VARCHAR(160),
    caption             TEXT,
    type                VARCHAR(20) NOT NULL
                        CHECK (type IN ('POST', 'REELS', 'STORIES')),
    status              VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
                        CHECK (status IN ('DRAFT', 'SCHEDULED', 'PUBLISHED', 'FAILED')),
    scheduled_at        TIMESTAMP,
    timezone            VARCHAR(50) NOT NULL DEFAULT 'America/Sao_Paulo',
    published_at        TIMESTAMP,
    failure_reason      TEXT,
    created_by          UUID,
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_publications_company ON publications (company_id);
CREATE INDEX idx_publications_company_status ON publications (company_id, status);
CREATE INDEX idx_publications_company_scheduled ON publications (company_id, scheduled_at);
CREATE INDEX idx_publications_company_created ON publications (company_id, created_at DESC);

ALTER TABLE publications ENABLE ROW LEVEL SECURITY;
ALTER TABLE publications FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON publications
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

CREATE TABLE publication_targets (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id            UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    publication_id        UUID NOT NULL REFERENCES publications(id) ON DELETE CASCADE,
    channel_id            UUID NOT NULL,
    channel_type          VARCHAR(20) NOT NULL,
    channel_provider      VARCHAR(30),
    channel_name          VARCHAR(120),
    external_account_id   VARCHAR(120),
    status                VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                          CHECK (status IN ('PENDING', 'PUBLISHED', 'FAILED')),
    external_post_id      VARCHAR(160),
    error_message         TEXT,
    published_at          TIMESTAMP,
    created_at            TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_publication_target UNIQUE (publication_id, channel_id)
);

CREATE INDEX idx_publication_targets_company ON publication_targets (company_id);
CREATE INDEX idx_publication_targets_publication ON publication_targets (publication_id);
CREATE INDEX idx_publication_targets_channel ON publication_targets (channel_id);

ALTER TABLE publication_targets ENABLE ROW LEVEL SECURITY;
ALTER TABLE publication_targets FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON publication_targets
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

CREATE TABLE publication_media (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id          UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    publication_id      UUID REFERENCES publications(id) ON DELETE CASCADE,
    storage_object_id   UUID REFERENCES storage_objects(id) ON DELETE SET NULL,
    media_kind          VARCHAR(10) NOT NULL CHECK (media_kind IN ('IMAGE', 'VIDEO')),
    mime_type           VARCHAR(120) NOT NULL,
    file_name           VARCHAR(255) NOT NULL,
    size_bytes          BIGINT NOT NULL,
    width               INT,
    height              INT,
    duration_seconds    INT,
    position            INT NOT NULL DEFAULT 0,
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_publication_media_company ON publication_media (company_id);
CREATE INDEX idx_publication_media_publication ON publication_media (publication_id, position);
CREATE INDEX idx_publication_media_storage ON publication_media (storage_object_id);

ALTER TABLE publication_media ENABLE ROW LEVEL SECURITY;
ALTER TABLE publication_media FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON publication_media
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

-- Permissões
INSERT INTO permissions (name, description, module, resource, action) VALUES
    ('publication:read',    'Read publications',    'publication', 'publication', 'read'),
    ('publication:create',  'Create publications',  'publication', 'publication', 'create'),
    ('publication:update',  'Update publications',  'publication', 'publication', 'update'),
    ('publication:delete',  'Delete publications',  'publication', 'publication', 'delete'),
    ('publication:publish', 'Publish/schedule publications', 'publication', 'publication', 'publish')
ON CONFLICT (name) DO NOTHING;

-- Grants por papel (todas empresas). RLS: seta company por iteração.
DO $$
DECLARE c RECORD; inserted INTEGER;
BEGIN
    FOR c IN SELECT id FROM companies LOOP
        PERFORM set_config('app.current_company_id', c.id::text, false);

        INSERT INTO role_permissions (role_id, permission_id)
        SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
        WHERE p.name LIKE 'publication:%'
          AND (
              (r.name = 'ADMIN')
              OR (r.name = 'MANAGER' AND p.name NOT IN ('publication:delete'))
              OR (r.name = 'AGENT' AND p.name IN ('publication:read', 'publication:create', 'publication:update'))
              OR (r.name = 'VIEWER' AND p.name IN ('publication:read'))
          )
        ON CONFLICT (role_id, permission_id) DO NOTHING;

        GET DIAGNOSTICS inserted = ROW_COUNT;
        IF inserted > 0 THEN
            RAISE NOTICE 'V209: granted % publication permissions for company %', inserted, c.id;
        END IF;
    END LOOP;
    PERFORM set_config('app.current_company_id', NULL::text, false);
END $$;

-- Reaplica grants CRUD para crm_app (tabelas novas pós V034/V062).
DO $$
DECLARE
    t text;
BEGIN
    FOR t IN
        SELECT tablename
        FROM pg_tables
        WHERE schemaname = 'public'
          AND tablename NOT IN ('flyway_schema_history', 'permissions')
        ORDER BY tablename
    LOOP
        EXECUTE format('GRANT SELECT, INSERT, UPDATE, DELETE ON public.%I TO crm_app', t);
    END LOOP;
END $$;

-- Scheduler multi-tenant para publicações agendadas (SECURITY DEFINER).
CREATE OR REPLACE FUNCTION app.publication_scheduler_candidates(p_limit INT)
RETURNS TABLE(publication_id UUID, company_id UUID)
LANGUAGE sql
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT p.id, p.company_id
      FROM publications p
     WHERE p.status = 'SCHEDULED'
       AND p.scheduled_at IS NOT NULL
       AND p.scheduled_at <= NOW()
     ORDER BY p.scheduled_at
     LIMIT p_limit;
$$;

REVOKE ALL ON FUNCTION app.publication_scheduler_candidates(INT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.publication_scheduler_candidates(INT) TO crm_app;
