-- V221: agente de e-mail (Eva) em campanhas e follow-up de workflow.

-- Nova categoria de agente: EMAIL (a V202 limitava a 5 categorias).
ALTER TABLE agent_profiles DROP CONSTRAINT chk_agent_profiles_category;
ALTER TABLE agent_profiles ADD CONSTRAINT chk_agent_profiles_category
    CHECK (category IN ('VENDAS', 'AGENDA', 'COBRANCA', 'ATENDIMENTO', 'POS_VENDA', 'EMAIL'));

-- Campanha por e-mail: agente redator e objetivo no lugar do modelo de mensagem.
ALTER TABLE campaign_channels
    -- SET NULL: excluir o agente não trava campanhas encerradas nem o delete_company em cascata;
    -- campanha sem agente fica bloqueada para envio e amostra.
    ADD COLUMN agent_profile_id UUID REFERENCES agent_profiles(id) ON DELETE SET NULL,
    ADD COLUMN objective        VARCHAR(1000),
    ADD COLUMN previewed_at     TIMESTAMP,
    ALTER COLUMN template_id DROP NOT NULL;
-- A conta SMTP da empresa não é um canal do omnichannel: o canal EMAIL fica sem provider.
ALTER TABLE campaign_channels ALTER COLUMN provider_channel_id DROP NOT NULL;
ALTER TABLE campaign_channels
    ADD CONSTRAINT chk_campaign_channels_email_writer CHECK (
        (channel_type = 'EMAIL' AND objective IS NOT NULL)
        OR (channel_type <> 'EMAIL' AND template_id IS NOT NULL AND provider_channel_id IS NOT NULL));

ALTER TABLE campaign_message_events ADD COLUMN email_subject VARCHAR(200);

-- Descadastro de e-mail (o WhatsApp continua liberado).
ALTER TABLE contacts ADD COLUMN email_opt_out_at TIMESTAMP;

-- Follow-up por e-mail de negócio parado: um por (workflow, negócio, etapa).
CREATE TABLE ai_email_followups (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id       UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    workflow_id      UUID NOT NULL REFERENCES workflows(id) ON DELETE CASCADE,
    opportunity_id   UUID NOT NULL REFERENCES opportunities(id) ON DELETE CASCADE,
    stage_id         UUID NOT NULL,
    contact_id       UUID REFERENCES contacts(id) ON DELETE SET NULL,
    agent_profile_id UUID REFERENCES agent_profiles(id) ON DELETE SET NULL,
    objective        VARCHAR(1000) NOT NULL,
    sends            INT NOT NULL DEFAULT 0,
    max_sends        INT NOT NULL DEFAULT 2 CHECK (max_sends BETWEEN 1 AND 5),
    every_hours      INT NOT NULL DEFAULT 72 CHECK (every_hours BETWEEN 24 AND 336),
    next_at          TIMESTAMP NOT NULL,
    last_subject     VARCHAR(200),
    failures         INT NOT NULL DEFAULT 0,
    status           VARCHAR(20) NOT NULL DEFAULT 'ATIVO'
                     CONSTRAINT chk_ai_email_followups_status CHECK (status IN ('ATIVO', 'CONCLUIDO', 'PARADO')),
    stop_reason      VARCHAR(60),
    created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_ai_email_followups UNIQUE (workflow_id, opportunity_id, stage_id)
);
CREATE INDEX idx_ai_email_followups_due ON ai_email_followups (status, next_at);
CREATE INDEX idx_ai_email_followups_company ON ai_email_followups (company_id, workflow_id);

ALTER TABLE ai_email_followups ENABLE ROW LEVEL SECURITY;
ALTER TABLE ai_email_followups FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON ai_email_followups
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON ai_email_followups TO crm_app;

-- Separação por especialidade (V210), como o workflow e o negócio.
SELECT app.apply_segment_isolation('public.ai_email_followups'::regclass);

-- O scanner roda sem tenant: esta função lista só os ids das empresas com follow-up vencido
-- (mesmo padrão de app.knowledge_chunk_candidates, V216).
CREATE OR REPLACE FUNCTION app.ai_email_followup_due_companies()
RETURNS SETOF uuid
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public
AS $$
    SELECT DISTINCT company_id
      FROM ai_email_followups
     WHERE status = 'ATIVO' AND next_at <= CURRENT_TIMESTAMP;
$$;

REVOKE ALL ON FUNCTION app.ai_email_followup_due_companies() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.ai_email_followup_due_companies() TO crm_app;
