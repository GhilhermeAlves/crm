-- V211__account_assistant.sql
-- Assistente da conta: copiloto interno de gestão. Nada aqui é lido pelos agentes do WhatsApp.

-- Custo, apuração e avaliação de cada resposta. As colunas são opcionais ou têm padrão:
-- a versão anterior do sistema continua gravando.
ALTER TABLE ai_messages
    ADD COLUMN cost_brl    NUMERIC(12, 6),
    -- Contagens usadas na resposta, separadas por vírgula (ex.: TASK_COUNT,WAITING).
    ADD COLUMN sources     VARCHAR(200),
    ADD COLUMN unanswered  BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN feedback    VARCHAR(10)
        CONSTRAINT chk_ai_messages_feedback CHECK (feedback IN ('LIKE', 'DISLIKE')),
    ADD COLUMN feedback_at TIMESTAMP;

-- O que cada pessoa adiou, dispensou ou não quer mais ver nas abas Hoje e Para crescer.
CREATE TABLE assistant_dismissals (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id  UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    user_id     UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    item_key    VARCHAR(80) NOT NULL,
    kind        VARCHAR(10) NOT NULL
                CONSTRAINT chk_assistant_dismissals_kind CHECK (kind IN ('SNOOZE', 'MUTE', 'DISMISS')),
    -- Sem prazo = não volta a aparecer.
    hidden_until TIMESTAMP,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_assistant_dismissals_user ON assistant_dismissals (company_id, user_id, item_key);

-- Autorizações de leitura de conversas antigas (LGPD, art. 7º, IX). O texto lido não é guardado.
CREATE TABLE assistant_history_consents (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id          UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    user_id             UUID REFERENCES users (id) ON DELETE SET NULL,
    user_name           VARCHAR(160),
    legal_basis         VARCHAR(60) NOT NULL,
    terms_version       VARCHAR(20) NOT NULL,
    sample_days         INT NOT NULL,
    conversations_read  INT NOT NULL DEFAULT 0,
    estimated_cost_brl  NUMERIC(12, 6),
    actual_cost_brl     NUMERIC(12, 6),
    status              VARCHAR(10) NOT NULL DEFAULT 'RUNNING'
                        CONSTRAINT chk_assistant_consents_status CHECK (status IN ('RUNNING', 'DONE', 'FAILED')),
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at         TIMESTAMP
);
CREATE INDEX idx_assistant_history_consents ON assistant_history_consents (company_id, created_at DESC);

CREATE TABLE assistant_history_suggestions (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id  UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    consent_id  UUID NOT NULL REFERENCES assistant_history_consents (id) ON DELETE CASCADE,
    question    VARCHAR(500) NOT NULL,
    answer      TEXT NOT NULL,
    status      VARCHAR(10) NOT NULL DEFAULT 'PENDING'
                CONSTRAINT chk_assistant_suggestions_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    decided_by  UUID REFERENCES users (id) ON DELETE SET NULL,
    decided_at  TIMESTAMP,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_assistant_history_suggestions ON assistant_history_suggestions (company_id, status, created_at);

-- Base de conhecimento só do Assistente da conta.
CREATE TABLE assistant_knowledge (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id     UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    suggestion_id  UUID REFERENCES assistant_history_suggestions (id) ON DELETE SET NULL,
    question       VARCHAR(500) NOT NULL,
    answer         TEXT NOT NULL,
    created_by     UUID REFERENCES users (id) ON DELETE SET NULL,
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_assistant_knowledge_company ON assistant_knowledge (company_id, created_at DESC);

ALTER TABLE assistant_dismissals ENABLE ROW LEVEL SECURITY;
ALTER TABLE assistant_dismissals FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON assistant_dismissals
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());

ALTER TABLE assistant_history_consents ENABLE ROW LEVEL SECURITY;
ALTER TABLE assistant_history_consents FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON assistant_history_consents
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());

ALTER TABLE assistant_history_suggestions ENABLE ROW LEVEL SECURITY;
ALTER TABLE assistant_history_suggestions FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON assistant_history_suggestions
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());

ALTER TABLE assistant_knowledge ENABLE ROW LEVEL SECURITY;
ALTER TABLE assistant_knowledge FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON assistant_knowledge
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());

GRANT SELECT, INSERT, UPDATE, DELETE ON assistant_dismissals TO crm_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON assistant_history_consents TO crm_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON assistant_history_suggestions TO crm_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON assistant_knowledge TO crm_app;

-- Separação por especialidade (V210), quando já instalada.
DO $$
DECLARE t TEXT;
BEGIN
    IF to_regprocedure('app.apply_segment_isolation(regclass)') IS NOT NULL THEN
        FOREACH t IN ARRAY ARRAY['assistant_dismissals', 'assistant_history_consents',
                                 'assistant_history_suggestions', 'assistant_knowledge'] LOOP
            EXECUTE format('SELECT app.apply_segment_isolation(%L::regclass)', 'public.' || t);
        END LOOP;
    END IF;
END $$;
