-- V187__pipeline_board.sql
-- Quadro do funil: número da oportunidade, ordem na coluna e tempo na etapa.
-- As colunas são opcionais ou têm padrão: a versão anterior do sistema continua gravando.
ALTER TABLE pipelines ADD COLUMN stale_days INT;
-- Sem valor, vale o prazo do funil; zero desliga o aviso na etapa.
ALTER TABLE stages ADD COLUMN stale_days INT;
ALTER TABLE opportunities
    ADD COLUMN number            BIGINT,
    ADD COLUMN board_position    INT NOT NULL DEFAULT 0,
    ADD COLUMN stage_entered_at  TIMESTAMP;

CREATE UNIQUE INDEX uq_opportunities_company_number ON opportunities (company_id, number);
CREATE INDEX idx_opportunities_board ON opportunities (pipeline_id, status, stage_id, board_position);

-- Último número usado em cada empresa.
CREATE TABLE opportunity_counters (
    company_id   UUID PRIMARY KEY REFERENCES companies (id) ON DELETE CASCADE,
    last_number  BIGINT NOT NULL DEFAULT 0
);

DO $$
DECLARE c RECORD;
BEGIN
    FOR c IN SELECT id FROM companies LOOP
        PERFORM set_config('app.current_company_id', c.id::text, true);

        UPDATE opportunities o
           SET number = n.number,
               stage_entered_at = COALESCE(
                   (SELECT MAX(h.changed_at) FROM opportunity_history h
                     WHERE h.opportunity_id = o.id AND h.to_stage_id = o.stage_id
                       AND h.from_stage_id IS DISTINCT FROM h.to_stage_id), o.created_at)
          FROM (SELECT id, ROW_NUMBER() OVER (ORDER BY created_at, id) AS number
                  FROM opportunities WHERE company_id = c.id) n
         WHERE o.id = n.id;

        INSERT INTO opportunity_counters (company_id, last_number)
        SELECT c.id, COALESCE(MAX(number), 0) FROM opportunities WHERE company_id = c.id;
    END LOOP;
    PERFORM set_config('app.current_company_id', '', true);
END $$;

ALTER TABLE opportunity_counters ENABLE ROW LEVEL SECURITY;
ALTER TABLE opportunity_counters FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON opportunity_counters
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON opportunity_counters TO crm_app;
