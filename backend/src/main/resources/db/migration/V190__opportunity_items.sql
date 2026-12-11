-- V190__opportunity_items.sql
-- Produtos e serviços da oportunidade. Nome e preço são copiados do catálogo na inclusão:
-- mudar o catálogo depois não muda o que já foi oferecido.
CREATE TABLE opportunity_items (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id      UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    opportunity_id  UUID NOT NULL REFERENCES opportunities (id) ON DELETE CASCADE,
    catalog_item_id UUID REFERENCES catalog_items (id) ON DELETE SET NULL,
    name            VARCHAR(160) NOT NULL,
    quantity        NUMERIC(10, 2) NOT NULL CONSTRAINT chk_opportunity_items_quantity CHECK (quantity > 0),
    unit_price      NUMERIC(12, 2) NOT NULL CONSTRAINT chk_opportunity_items_price CHECK (unit_price >= 0),
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_opportunity_items_opportunity ON opportunity_items (opportunity_id, created_at);

ALTER TABLE opportunity_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE opportunity_items FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON opportunity_items
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON opportunity_items TO crm_app;
