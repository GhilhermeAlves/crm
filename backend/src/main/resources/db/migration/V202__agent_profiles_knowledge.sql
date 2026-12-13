-- V202__agent_profiles_knowledge.sql
-- Fase 3 da IA: vários agentes por empresa (um por número de WhatsApp),
-- base de conhecimento e perguntas sem resposta.
--
--   * agent_profiles          — N perfis por empresa. O agent_config atual vira
--                               o perfil padrão (is_default) de cada empresa.
--                               agent_config continua sendo a fonte das chaves
--                               gerais (IA ligada, auto-resposta, modelo,
--                               cooldown, voz): nada muda para quem não mexer.
--   * omnichannel_channels.agent_profile_id      — agente do número.
--   * omnichannel_conversations.agent_profile_id — agente atual da conversa
--                               (preenchido no handoff para o próximo agente).
--   * ai_knowledge_documents  — textos/FAQs (global ou por agente), com busca
--                               full-text em português.
--   * ai_unanswered_questions — dúvidas que o agente não soube responder.

CREATE TABLE agent_profiles (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id             UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    name                   VARCHAR(120) NOT NULL,
    description            VARCHAR(500),
    persona                TEXT,
    objective              TEXT,
    tone                   VARCHAR(500),
    instructions           TEXT,
    avatar_category        VARCHAR(20) NOT NULL DEFAULT 'ROBOS'
                           CONSTRAINT chk_agent_profiles_avatar_category
                           CHECK (avatar_category IN ('PESSOAS', 'ILUSTRADO', 'ROBOS', 'EMOJIS')),
    avatar_id              VARCHAR(60),
    category               VARCHAR(20) NOT NULL DEFAULT 'ATENDIMENTO'
                           CONSTRAINT chk_agent_profiles_category
                           CHECK (category IN ('VENDAS', 'AGENDA', 'COBRANCA', 'ATENDIMENTO', 'POS_VENDA')),
    rules_conversation     JSONB NOT NULL DEFAULT '[]'::jsonb,
    rules_system           JSONB NOT NULL DEFAULT '[]'::jsonb,
    rules_voice            JSONB NOT NULL DEFAULT '[]'::jsonb,
    voice_enabled          BOOLEAN NOT NULL DEFAULT FALSE,
    next_agent_profile_id  UUID REFERENCES agent_profiles (id) ON DELETE SET NULL,
    template_code          VARCHAR(60),
    is_active              BOOLEAN NOT NULL DEFAULT TRUE,
    is_default             BOOLEAN NOT NULL DEFAULT FALSE,
    created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_agent_profiles_not_self_next CHECK (next_agent_profile_id IS NULL OR next_agent_profile_id <> id)
);

CREATE INDEX idx_agent_profiles_company ON agent_profiles (company_id);
CREATE UNIQUE INDEX uq_agent_profiles_default ON agent_profiles (company_id) WHERE is_default;

ALTER TABLE omnichannel_channels
    ADD COLUMN agent_profile_id UUID REFERENCES agent_profiles (id) ON DELETE SET NULL;
CREATE INDEX idx_omnichannel_channels_agent_profile ON omnichannel_channels (agent_profile_id);

ALTER TABLE omnichannel_conversations
    ADD COLUMN agent_profile_id UUID REFERENCES agent_profiles (id) ON DELETE SET NULL;

CREATE TABLE ai_knowledge_documents (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id        UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    agent_profile_id  UUID REFERENCES agent_profiles (id) ON DELETE CASCADE,
    title             VARCHAR(200) NOT NULL,
    content           TEXT NOT NULL,
    source_type       VARCHAR(10) NOT NULL DEFAULT 'TEXT'
                      CONSTRAINT chk_ai_knowledge_source_type
                      CHECK (source_type IN ('TEXT', 'FAQ', 'FILE')),
    is_active         BOOLEAN NOT NULL DEFAULT TRUE,
    search_vector     TSVECTOR,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Vetor de busca mantido por trigger (título peso A, conteúdo peso B), em vez de
-- coluna gerada: evita depender da imutabilidade do to_tsvector na geração.
CREATE OR REPLACE FUNCTION app.ai_knowledge_search_vector()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    NEW.search_vector :=
        setweight(to_tsvector('portuguese'::regconfig, coalesce(NEW.title, '')), 'A')
        || setweight(to_tsvector('portuguese'::regconfig, coalesce(NEW.content, '')), 'B');
    RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION app.ai_knowledge_search_vector() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.ai_knowledge_search_vector() TO crm_app;

CREATE TRIGGER trg_ai_knowledge_search_vector
    BEFORE INSERT OR UPDATE OF title, content ON ai_knowledge_documents
    FOR EACH ROW EXECUTE FUNCTION app.ai_knowledge_search_vector();

CREATE INDEX idx_ai_knowledge_company ON ai_knowledge_documents (company_id, agent_profile_id);
CREATE INDEX idx_ai_knowledge_search ON ai_knowledge_documents USING GIN (search_vector);

CREATE TABLE ai_unanswered_questions (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id        UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    agent_profile_id  UUID REFERENCES agent_profiles (id) ON DELETE SET NULL,
    conversation_id   UUID REFERENCES omnichannel_conversations (id) ON DELETE SET NULL,
    question_text     VARCHAR(1000) NOT NULL,
    answer_text       TEXT,
    status            VARCHAR(10) NOT NULL DEFAULT 'OPEN'
                      CONSTRAINT chk_ai_unanswered_status
                      CHECK (status IN ('OPEN', 'ANSWERED', 'IGNORED')),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    resolved_at       TIMESTAMPTZ
);

CREATE INDEX idx_ai_unanswered_company_status ON ai_unanswered_questions (company_id, status, created_at DESC);

-- RLS ----------------------------------------------------------------------
ALTER TABLE agent_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE agent_profiles FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON agent_profiles
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

ALTER TABLE ai_knowledge_documents ENABLE ROW LEVEL SECURITY;
ALTER TABLE ai_knowledge_documents FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON ai_knowledge_documents
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

ALTER TABLE ai_unanswered_questions ENABLE ROW LEVEL SECURITY;
ALTER TABLE ai_unanswered_questions FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON ai_unanswered_questions
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

GRANT SELECT, INSERT, UPDATE, DELETE ON agent_profiles TO crm_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ai_knowledge_documents TO crm_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ai_unanswered_questions TO crm_app;

-- Retrocompatibilidade: o agent_config de cada empresa vira o perfil padrão.
-- Rodado empresa a empresa com o tenant setado, por causa do RLS FORCE.
DO $$
DECLARE
    c RECORD;
BEGIN
    FOR c IN SELECT id FROM companies LOOP
        PERFORM set_config('app.current_company_id', c.id::text, true);
        INSERT INTO agent_profiles (company_id, name, description, persona, objective, tone, instructions,
                                    rules_conversation, voice_enabled, is_active, is_default, created_at, updated_at)
        SELECT ac.company_id,
               COALESCE(NULLIF(TRIM(ac.agent_name), ''), 'Léo'),
               ac.agent_description,
               ac.persona,
               ac.objective,
               ac.tone,
               CASE
                   WHEN jsonb_array_length(COALESCE(ac.instructions, '[]'::jsonb)) > 0
                       THEN (SELECT string_agg(value, E'\n') FROM jsonb_array_elements_text(ac.instructions))
                   ELSE ac.system_prompt
               END,
               COALESCE(ac.rules, '[]'::jsonb),
               ac.voice_reply_mode IS DISTINCT FROM 'NEVER',
               TRUE,
               TRUE,
               now(),
               now()
          FROM agent_config ac
         WHERE ac.company_id = c.id;
    END LOOP;
END $$;
