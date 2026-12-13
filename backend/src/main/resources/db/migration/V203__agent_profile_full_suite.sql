-- V203__agent_profile_full_suite.sql
-- Fase 3.1: configuração completa do agente (7 abas), status de ativação,
-- assuntos da base, histórico de versões, modo sombra e conjunto de teste.
--
-- agent_profiles.status substitui o liga/desliga simples; is_active continua
-- existindo e é mantido em sincronia pelo backend (ativo = LIGADO ou
-- SO_EM_FLUXOS). Perfis atuais: ativos viram LIGADO, inativos viram PAUSADO.

ALTER TABLE agent_profiles
    ADD COLUMN status                  VARCHAR(20) NOT NULL DEFAULT 'RASCUNHO'
        CONSTRAINT chk_agent_profiles_status
        CHECK (status IN ('LIGADO', 'SO_EM_FLUXOS', 'PAUSADO', 'RASCUNHO')),
    ADD COLUMN avatar_url              TEXT,
    ADD COLUMN model_name              VARCHAR(60) NOT NULL DEFAULT 'gpt-4o-mini',
    ADD COLUMN temperature             NUMERIC(3, 2) NOT NULL DEFAULT 0.50
        CONSTRAINT chk_agent_profiles_temperature CHECK (temperature BETWEEN 0 AND 2),
    ADD COLUMN greeting_message        TEXT,
    ADD COLUMN tone_of_voice           VARCHAR(20) NOT NULL DEFAULT 'AMIGAVEL'
        CONSTRAINT chk_agent_profiles_tone
        CHECK (tone_of_voice IN ('AMIGAVEL', 'FORMAL', 'DIVERTIDO', 'OBJETIVO')),
    ADD COLUMN response_length         VARCHAR(20) NOT NULL DEFAULT 'EQUILIBRADAS'
        CONSTRAINT chk_agent_profiles_length
        CHECK (response_length IN ('CURTAS', 'EQUILIBRADAS', 'DETALHADAS')),
    ADD COLUMN language_mode           VARCHAR(20) NOT NULL DEFAULT 'SEGUIR_CANAL'
        CONSTRAINT chk_agent_profiles_language
        CHECK (language_mode IN ('SEGUIR_CANAL', 'DETECTAR_AUTO')),
    ADD COLUMN memory_window           INT NOT NULL DEFAULT 20
        CONSTRAINT chk_agent_profiles_memory CHECK (memory_window IN (10, 20, 40)),
    ADD COLUMN behavior_flags          JSONB NOT NULL DEFAULT
        '{"use_emojis": false, "handoff_on_unknown": true, "can_schedule": false, "debounce_messages": true, "understand_audio": true, "reply_with_audio": false}'::jsonb,
    ADD COLUMN business_hours_mode     VARCHAR(30) NOT NULL DEFAULT 'QUALQUER_HORA'
        CONSTRAINT chk_agent_profiles_hours
        CHECK (business_hours_mode IN ('QUALQUER_HORA', 'HORARIO_COMERCIAL_CONTA')),
    ADD COLUMN out_of_hours_action     VARCHAR(20) NOT NULL DEFAULT 'AVISAR'
        CONSTRAINT chk_agent_profiles_out_of_hours
        CHECK (out_of_hours_action IN ('AVISAR', 'TRANSFERIR', 'IGNORAR')),
    ADD COLUMN typing_wait_seconds     INT
        CONSTRAINT chk_agent_profiles_typing CHECK (typing_wait_seconds IS NULL OR typing_wait_seconds BETWEEN 0 AND 120),
    ADD COLUMN forbidden_topics        JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN max_fallback_attempts   INT
        CONSTRAINT chk_agent_profiles_attempts CHECK (max_fallback_attempts IS NULL OR max_fallback_attempts BETWEEN 1 AND 10),
    ADD COLUMN last_tested_at          TIMESTAMPTZ,
    ADD COLUMN shadow_mode_enabled     BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN voice_name              VARCHAR(40) NOT NULL DEFAULT 'coral',
    ADD COLUMN answer_calls            BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN call_voice              VARCHAR(40) NOT NULL DEFAULT 'marin',
    ADD COLUMN call_pace               VARCHAR(20) NOT NULL DEFAULT 'normal',
    ADD COLUMN intents                 JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN connected_app_categories JSONB NOT NULL DEFAULT '[]'::jsonb;

-- Perfis existentes: o RLS FORCE exige o tenant, então a atualização é por empresa.
DO $$
DECLARE
    c RECORD;
BEGIN
    FOR c IN SELECT id FROM companies LOOP
        PERFORM set_config('app.current_company_id', c.id::text, true);
        UPDATE agent_profiles
           SET status = CASE WHEN is_active THEN 'LIGADO' ELSE 'PAUSADO' END
         WHERE company_id = c.id;
    END LOOP;
END $$;

-- Assuntos da base de conhecimento ------------------------------------------
CREATE TABLE ai_knowledge_topics (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id        UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    agent_profile_id  UUID REFERENCES agent_profiles (id) ON DELETE CASCADE,
    name              VARCHAR(120) NOT NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_ai_knowledge_topics_company ON ai_knowledge_topics (company_id, agent_profile_id);

ALTER TABLE ai_knowledge_documents
    ADD COLUMN topic_id           UUID REFERENCES ai_knowledge_topics (id) ON DELETE SET NULL,
    ADD COLUMN source_url         TEXT,
    ADD COLUMN processing_status  VARCHAR(20) NOT NULL DEFAULT 'READY'
        CONSTRAINT chk_ai_knowledge_processing CHECK (processing_status IN ('PROCESSING', 'READY', 'ERROR'));

ALTER TABLE ai_knowledge_documents DROP CONSTRAINT chk_ai_knowledge_source_type;
ALTER TABLE ai_knowledge_documents ADD CONSTRAINT chk_ai_knowledge_source_type
    CHECK (source_type IN ('TEXT', 'FAQ', 'FILE', 'SITE', 'YOUTUBE'));

-- Histórico de versões (uma por salvamento) ----------------------------------
CREATE TABLE agent_profile_versions (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id        UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    agent_profile_id  UUID NOT NULL REFERENCES agent_profiles (id) ON DELETE CASCADE,
    version_number    INT NOT NULL,
    snapshot          JSONB NOT NULL,
    created_by        UUID REFERENCES users (id) ON DELETE SET NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_agent_profile_versions UNIQUE (agent_profile_id, version_number)
);
CREATE INDEX idx_agent_profile_versions_company ON agent_profile_versions (company_id, agent_profile_id);

-- Modo sombra ------------------------------------------------------------------
CREATE TABLE agent_shadow_logs (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id          UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    agent_profile_id    UUID NOT NULL REFERENCES agent_profiles (id) ON DELETE CASCADE,
    conversation_id     UUID REFERENCES omnichannel_conversations (id) ON DELETE CASCADE,
    inbound_message_id  UUID,
    suggested_reply     TEXT NOT NULL,
    human_reply         TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_agent_shadow_logs_agent ON agent_shadow_logs (company_id, agent_profile_id, created_at DESC);

-- Conjunto de teste ------------------------------------------------------------
CREATE TABLE agent_test_suite_conversations (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id        UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    agent_profile_id  UUID NOT NULL REFERENCES agent_profiles (id) ON DELETE CASCADE,
    conversation_id   UUID NOT NULL REFERENCES omnichannel_conversations (id) ON DELETE CASCADE,
    added_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_agent_test_suite ON agent_test_suite_conversations (company_id, agent_profile_id, conversation_id);

-- RLS ----------------------------------------------------------------------------
ALTER TABLE ai_knowledge_topics ENABLE ROW LEVEL SECURITY;
ALTER TABLE ai_knowledge_topics FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON ai_knowledge_topics
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

ALTER TABLE agent_profile_versions ENABLE ROW LEVEL SECURITY;
ALTER TABLE agent_profile_versions FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON agent_profile_versions
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

ALTER TABLE agent_shadow_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE agent_shadow_logs FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON agent_shadow_logs
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

ALTER TABLE agent_test_suite_conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE agent_test_suite_conversations FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON agent_test_suite_conversations
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

GRANT SELECT, INSERT, UPDATE, DELETE ON ai_knowledge_topics TO crm_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON agent_profile_versions TO crm_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON agent_shadow_logs TO crm_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON agent_test_suite_conversations TO crm_app;
