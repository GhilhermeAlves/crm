-- V189__pipeline_entry_rules.sql
-- Entrada automática de quem escreve para a empresa. Sem linha ou com enabled = false, nada muda.
CREATE TABLE pipeline_entry_rules (
    pipeline_id     UUID PRIMARY KEY REFERENCES pipelines (id) ON DELETE CASCADE,
    company_id      UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    enabled         BOOLEAN NOT NULL DEFAULT FALSE,
    -- LEAD: só a coluna Novos leads. OPPORTUNITY: cartão direto na primeira etapa.
    target          VARCHAR(12) NOT NULL DEFAULT 'LEAD'
                    CONSTRAINT chk_pipeline_entry_rules_target CHECK (target IN ('LEAD', 'OPPORTUNITY')),
    -- Vazio = todos os canais.
    channel_ids     UUID[] NOT NULL DEFAULT '{}',
    only_new        BOOLEAN NOT NULL DEFAULT TRUE,
    repeat_days     INTEGER NOT NULL DEFAULT 30,
    default_value   DECIMAL(15, 2),
    assigned_to     UUID REFERENCES users (id) ON DELETE SET NULL,
    updated_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_pipeline_entry_rules_company ON pipeline_entry_rules (company_id) WHERE enabled;

ALTER TABLE pipeline_entry_rules ENABLE ROW LEVEL SECURITY;
ALTER TABLE pipeline_entry_rules FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON pipeline_entry_rules
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON pipeline_entry_rules TO crm_app;

-- Por onde o lead entrou. Vazio nos leads cadastrados à mão, importados ou criados pela IA.
ALTER TABLE leads
    ADD COLUMN pipeline_id UUID REFERENCES pipelines (id) ON DELETE SET NULL,
    ADD COLUMN channel_id  UUID REFERENCES omnichannel_channels (id) ON DELETE SET NULL;

CREATE INDEX idx_opportunities_contact ON opportunities (company_id, contact_id);
