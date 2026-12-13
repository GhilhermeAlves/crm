-- V200__ai_usage_accounting.sql
-- Fase 1 (MVP): medir o consumo de IA por empresa e alertar (sem bloquear)
-- quando o gasto mensal atinge o orçamento configurado.

CREATE TABLE ai_model_pricing (
    model                   VARCHAR(80) PRIMARY KEY,
    input_price_per_1m_usd  NUMERIC(12, 6) NOT NULL,
    output_price_per_1m_usd NUMERIC(12, 6) NOT NULL,
    usd_to_brl_rate         NUMERIC(12, 6) NOT NULL DEFAULT 5.500000,
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO ai_model_pricing (model, input_price_per_1m_usd, output_price_per_1m_usd)
VALUES
    ('gpt-4o-mini', 0.150000, 0.600000),
    ('gpt-4o',      2.500000, 10.000000)
ON CONFLICT (model) DO NOTHING;

CREATE TABLE ai_usage_ledger (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id    UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    user_id       UUID REFERENCES users (id) ON DELETE SET NULL,
    source        VARCHAR(20) NOT NULL
                  CONSTRAINT chk_ai_usage_ledger_source
                  CHECK (source IN ('ASSISTANT', 'COPILOT', 'AGENT', 'MEDIA')),
    feature       VARCHAR(120),
    model         VARCHAR(80),
    input_tokens  INT,
    output_tokens INT,
    cost_brl      NUMERIC(12, 6),
    ref_id        VARCHAR(120),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_ai_usage_ledger_tokens CHECK (
        (input_tokens IS NULL OR input_tokens >= 0)
        AND (output_tokens IS NULL OR output_tokens >= 0)),
    CONSTRAINT chk_ai_usage_ledger_cost CHECK (cost_brl IS NULL OR cost_brl >= 0)
);

CREATE INDEX idx_ai_usage_ledger_company_created
    ON ai_usage_ledger (company_id, created_at DESC);
CREATE INDEX idx_ai_usage_ledger_company_source_created
    ON ai_usage_ledger (company_id, source, created_at DESC);

CREATE TABLE ai_company_budget (
    company_id            UUID PRIMARY KEY REFERENCES companies (id) ON DELETE CASCADE,
    available_balance_brl NUMERIC(12, 2) NOT NULL DEFAULT 0
                          CONSTRAINT chk_ai_company_budget_available CHECK (available_balance_brl >= 0),
    monthly_allowance_brl NUMERIC(12, 2) NOT NULL DEFAULT 0
                          CONSTRAINT chk_ai_company_budget_allowance CHECK (monthly_allowance_brl >= 0),
    pipeline_limit_brl    NUMERIC(12, 2) NOT NULL DEFAULT 0
                          CONSTRAINT chk_ai_company_budget_pipeline CHECK (pipeline_limit_brl >= 0),
    hard_block_enabled    BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE ai_usage_ledger ENABLE ROW LEVEL SECURITY;
ALTER TABLE ai_usage_ledger FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON ai_usage_ledger
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

ALTER TABLE ai_company_budget ENABLE ROW LEVEL SECURITY;
ALTER TABLE ai_company_budget FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON ai_company_budget
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

-- ai_model_pricing é catálogo global (sem company_id): sem RLS de tenant.
GRANT SELECT, INSERT, UPDATE, DELETE ON ai_model_pricing TO crm_app;
GRANT SELECT, INSERT ON ai_usage_ledger TO crm_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ai_company_budget TO crm_app;
