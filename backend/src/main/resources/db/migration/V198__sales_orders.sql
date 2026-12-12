-- V198__sales_orders.sql
-- Tela Pedidos: pedidos lançados pela equipe (e, no futuro, pela loja), com etapas de entrega.
CREATE TABLE sales_orders (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id        UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    -- Número sequencial por empresa, o que o cliente vê ("#12").
    number            INTEGER NOT NULL,
    contact_id        UUID REFERENCES contacts (id) ON DELETE SET NULL,
    customer_name     VARCHAR(150) NOT NULL,
    customer_phone    VARCHAR(30),
    -- DELIVERY (entrega) ou PICKUP (retirada).
    fulfillment       VARCHAR(16) NOT NULL DEFAULT 'DELIVERY'
        CONSTRAINT chk_sales_orders_fulfillment CHECK (fulfillment IN ('DELIVERY', 'PICKUP')),
    address           VARCHAR(500),
    payment_method    VARCHAR(40),
    paid              BOOLEAN NOT NULL DEFAULT FALSE,
    status            VARCHAR(20) NOT NULL DEFAULT 'NEW'
        CONSTRAINT chk_sales_orders_status CHECK (status IN
            ('NEW', 'CONFIRMED', 'PREPARING', 'READY', 'OUT_FOR_DELIVERY', 'DELIVERED', 'CANCELLED')),
    subtotal          NUMERIC(12, 2) NOT NULL DEFAULT 0,
    delivery_fee      NUMERIC(12, 2) NOT NULL DEFAULT 0 CONSTRAINT chk_sales_orders_fee CHECK (delivery_fee >= 0),
    total             NUMERIC(12, 2) NOT NULL DEFAULT 0,
    notes             VARCHAR(1000),
    cancel_reason     VARCHAR(300),
    created_by        UUID,
    created_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status_changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_sales_orders_number UNIQUE (company_id, number)
);
CREATE INDEX idx_sales_orders_company_status ON sales_orders (company_id, status, created_at DESC);

CREATE TABLE sales_order_items (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id   UUID NOT NULL REFERENCES sales_orders (id) ON DELETE CASCADE,
    company_id UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    -- Produto do catálogo; sem FK para o pedido antigo não travar a exclusão do produto.
    item_id    UUID,
    name       VARCHAR(200) NOT NULL,
    quantity   NUMERIC(12, 3) NOT NULL CONSTRAINT chk_sales_order_items_qty CHECK (quantity > 0),
    unit_price NUMERIC(12, 2) NOT NULL CONSTRAINT chk_sales_order_items_price CHECK (unit_price >= 0),
    position   INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX idx_sales_order_items_order ON sales_order_items (order_id, position);
CREATE INDEX idx_sales_order_items_company ON sales_order_items (company_id);

ALTER TABLE sales_orders ENABLE ROW LEVEL SECURITY;
ALTER TABLE sales_orders FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON sales_orders
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
ALTER TABLE sales_order_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE sales_order_items FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON sales_order_items
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON sales_orders, sales_order_items TO crm_app;
