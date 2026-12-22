-- Produto sob encomenda: o agente vende sem olhar o estoque (a peça é feita depois do pedido).
ALTER TABLE catalog_items ADD COLUMN made_to_order BOOLEAN NOT NULL DEFAULT FALSE;

-- "Avise quando chegar": quem pediu um produto sem estoque recebe um WhatsApp quando ele volta.
CREATE TABLE stock_waitlist (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id       UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    catalog_item_id  UUID NOT NULL REFERENCES catalog_items(id) ON DELETE CASCADE,
    conversation_id  UUID NOT NULL REFERENCES omnichannel_conversations(id) ON DELETE CASCADE,
    contact_id       UUID REFERENCES contacts(id) ON DELETE SET NULL,
    quantity         INT CHECK (quantity IS NULL OR quantity > 0),
    created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    notified_at      TIMESTAMP
);
-- Um aviso pendente por produto e conversa.
CREATE UNIQUE INDEX uq_stock_waitlist_pending ON stock_waitlist (catalog_item_id, conversation_id)
    WHERE notified_at IS NULL;
CREATE INDEX idx_stock_waitlist_item ON stock_waitlist (company_id, catalog_item_id) WHERE notified_at IS NULL;

ALTER TABLE stock_waitlist ENABLE ROW LEVEL SECURITY;
ALTER TABLE stock_waitlist FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON stock_waitlist
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON stock_waitlist TO crm_app;

SELECT app.apply_segment_isolation('public.stock_waitlist'::regclass);
