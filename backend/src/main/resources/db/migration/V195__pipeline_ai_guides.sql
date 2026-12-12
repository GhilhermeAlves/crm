-- V195__pipeline_ai_guides.sql
-- Documentação do pipeline para o Léo: como a empresa vende e o que fazer em cada etapa.
-- O Léo lê este texto para sugerir o próximo passo de cada negócio.
CREATE TABLE pipeline_ai_guides (
    pipeline_id UUID PRIMARY KEY REFERENCES pipelines (id) ON DELETE CASCADE,
    company_id  UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    content     TEXT NOT NULL DEFAULT ''
                CONSTRAINT chk_pipeline_ai_guides_size CHECK (char_length(content) <= 20000),
    updated_by  UUID REFERENCES users (id) ON DELETE SET NULL,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_pipeline_ai_guides_company ON pipeline_ai_guides (company_id);

ALTER TABLE pipeline_ai_guides ENABLE ROW LEVEL SECURITY;
ALTER TABLE pipeline_ai_guides FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON pipeline_ai_guides
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON pipeline_ai_guides TO crm_app;
