-- V197__catalog_product_details.sql
-- Tela Produtos: foto, código de barras, controle de estoque, vitrine e variações.
-- Fica fora de catalog_items para não mexer no catálogo de serviços nem no estoque (V095).
CREATE TABLE catalog_item_details (
    item_id       UUID PRIMARY KEY REFERENCES catalog_items (id) ON DELETE CASCADE,
    company_id    UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    -- storage_objects.id da foto; sem FK para a foto apagada não travar o produto.
    photo_id      UUID,
    barcode       VARCHAR(32),
    -- Desligado: vende sem limite.
    track_stock   BOOLEAN NOT NULL DEFAULT FALSE,
    show_in_store BOOLEAN NOT NULL DEFAULT TRUE,
    -- Opções das variações: [{"name":"Tamanho","values":["P","M"]}]
    options       JSONB NOT NULL DEFAULT '[]'::jsonb,
    updated_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_catalog_item_details_company ON catalog_item_details (company_id);

CREATE TABLE catalog_item_variants (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    item_id    UUID NOT NULL REFERENCES catalog_items (id) ON DELETE CASCADE,
    company_id UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    -- "P" ou "P / Azul"
    name       VARCHAR(120) NOT NULL,
    sku        VARCHAR(64),
    -- Nulo: usa o preço do produto.
    price      NUMERIC(12, 2) CONSTRAINT chk_catalog_item_variants_price CHECK (price IS NULL OR price >= 0),
    -- Nulo: ilimitado.
    stock      INTEGER CONSTRAINT chk_catalog_item_variants_stock CHECK (stock IS NULL OR stock >= 0),
    active     BOOLEAN NOT NULL DEFAULT TRUE,
    position   INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX idx_catalog_item_variants_item ON catalog_item_variants (item_id, position);
CREATE INDEX idx_catalog_item_variants_company ON catalog_item_variants (company_id);

ALTER TABLE catalog_item_details ENABLE ROW LEVEL SECURITY;
ALTER TABLE catalog_item_details FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON catalog_item_details
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
ALTER TABLE catalog_item_variants ENABLE ROW LEVEL SECURITY;
ALTER TABLE catalog_item_variants FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON catalog_item_variants
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON catalog_item_details, catalog_item_variants TO crm_app;
