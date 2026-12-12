-- V196__pipeline_display.sql
-- Como o pipeline aparece: grupo na lista, tipo (vendas com valor ou gestão sem valor), nome do item
-- ("negócio", "cliente", "caso"…) e as colunas de ganho e perda. Sem linha, vale o padrão.
CREATE TABLE pipeline_display (
    pipeline_id UUID PRIMARY KEY REFERENCES pipelines (id) ON DELETE CASCADE,
    company_id  UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    group_name  VARCHAR(60),
    kind        VARCHAR(12) NOT NULL DEFAULT 'SALES'
                CONSTRAINT chk_pipeline_display_kind CHECK (kind IN ('SALES', 'MANAGEMENT')),
    -- Singular e plural; nulos = "negócio" / "negócios".
    item_label  VARCHAR(30),
    item_plural VARCHAR(30),
    show_won    BOOLEAN NOT NULL DEFAULT TRUE,
    won_name    VARCHAR(40),
    won_color   VARCHAR(7),
    show_lost   BOOLEAN NOT NULL DEFAULT TRUE,
    lost_name   VARCHAR(40),
    lost_color  VARCHAR(7),
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_pipeline_display_company ON pipeline_display (company_id);

ALTER TABLE pipeline_display ENABLE ROW LEVEL SECURITY;
ALTER TABLE pipeline_display FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON pipeline_display
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON pipeline_display TO crm_app;
