-- V201__ai_insights_ratings_governance.sql
-- Fase 2 (V2) da plataforma de IA:
--   * ai_insights            — insights proativos (fila/SLA) com snooze/mute.
--   * ai_conversation_ratings — avaliação do copiloto no fechamento do atendimento.
--   * ai_governance_settings  — governança do copiloto (nota no fechamento e
--                               instruções extras compartilhadas pela empresa).

CREATE TABLE ai_insights (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id    UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    type          VARCHAR(40) NOT NULL,
    severity      VARCHAR(20) NOT NULL
                  CONSTRAINT chk_ai_insights_severity
                  CHECK (severity IN ('INFO', 'WARNING', 'CRITICAL')),
    title         VARCHAR(200) NOT NULL,
    description   TEXT,
    action_label  VARCHAR(80),
    action_route  VARCHAR(200),
    metadata      JSONB,
    status        VARCHAR(20) NOT NULL DEFAULT 'OPEN'
                  CONSTRAINT chk_ai_insights_status
                  CHECK (status IN ('OPEN', 'SNOOZED', 'MUTED', 'RESOLVED')),
    snoozed_until TIMESTAMPTZ,
    muted         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_ai_insights_company_status
    ON ai_insights (company_id, status, created_at DESC);
-- Um insight aberto por tipo/empresa: o job atualiza em vez de duplicar.
CREATE UNIQUE INDEX uq_ai_insights_open_type
    ON ai_insights (company_id, type) WHERE status = 'OPEN';

CREATE TABLE ai_conversation_ratings (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id            UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    conversation_id       UUID NOT NULL REFERENCES omnichannel_conversations (id) ON DELETE CASCADE,
    user_id               UUID REFERENCES users (id) ON DELETE SET NULL,
    rating_clarity        SMALLINT NOT NULL
                          CONSTRAINT chk_ai_rating_clarity CHECK (rating_clarity BETWEEN 1 AND 5),
    rating_assertiveness  SMALLINT NOT NULL
                          CONSTRAINT chk_ai_rating_assertiveness CHECK (rating_assertiveness BETWEEN 1 AND 5),
    rating_objectivity    SMALLINT NOT NULL
                          CONSTRAINT chk_ai_rating_objectivity CHECK (rating_objectivity BETWEEN 1 AND 5),
    rating_helpfulness    SMALLINT NOT NULL
                          CONSTRAINT chk_ai_rating_helpfulness CHECK (rating_helpfulness BETWEEN 1 AND 5),
    comment               VARCHAR(1000),
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_ai_conversation_ratings_conversation UNIQUE (company_id, conversation_id)
);

CREATE INDEX idx_ai_conversation_ratings_company
    ON ai_conversation_ratings (company_id, created_at DESC);

CREATE TABLE ai_governance_settings (
    company_id                  UUID PRIMARY KEY REFERENCES companies (id) ON DELETE CASCADE,
    rating_enabled              BOOLEAN NOT NULL DEFAULT FALSE,
    copilot_extra_instructions  TEXT,
    updated_at                  TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE ai_insights ENABLE ROW LEVEL SECURITY;
ALTER TABLE ai_insights FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON ai_insights
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

ALTER TABLE ai_conversation_ratings ENABLE ROW LEVEL SECURITY;
ALTER TABLE ai_conversation_ratings FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON ai_conversation_ratings
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

ALTER TABLE ai_governance_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE ai_governance_settings FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON ai_governance_settings
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

GRANT SELECT, INSERT, UPDATE, DELETE ON ai_insights TO crm_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ai_conversation_ratings TO crm_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ai_governance_settings TO crm_app;
