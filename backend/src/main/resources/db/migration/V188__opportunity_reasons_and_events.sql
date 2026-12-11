-- V188__opportunity_reasons_and_events.sql
-- Motivos de ganho e de perda. Os iniciais são criados pela aplicação na primeira consulta
-- da empresa; remover só desativa, por isso empresa sem nenhuma linha = nunca usou.
CREATE TABLE opportunity_reasons (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id  UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    kind        VARCHAR(4) NOT NULL CONSTRAINT chk_opportunity_reasons_kind CHECK (kind IN ('WON', 'LOST')),
    name        VARCHAR(80) NOT NULL,
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uq_opportunity_reasons_name ON opportunity_reasons (company_id, kind, LOWER(name));

-- O nome fica gravado: renomear o motivo não muda o histórico. O texto livre da perda
-- continua em loss_reason.
ALTER TABLE opportunities
    ADD COLUMN reason_id    UUID REFERENCES opportunity_reasons (id) ON DELETE SET NULL,
    ADD COLUMN reason_name  VARCHAR(80);

-- Tudo o que mudou na oportunidade. Só se acrescenta.
CREATE TABLE opportunity_events (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id      UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    opportunity_id  UUID NOT NULL REFERENCES opportunities (id) ON DELETE CASCADE,
    type            VARCHAR(20) NOT NULL,
    from_value      VARCHAR(255),
    to_value        VARCHAR(255),
    from_stage_id   UUID REFERENCES stages (id) ON DELETE SET NULL,
    to_stage_id     UUID REFERENCES stages (id) ON DELETE SET NULL,
    note            TEXT,
    actor_id        UUID REFERENCES users (id) ON DELETE SET NULL,
    actor_name      VARCHAR(255),
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_opportunity_events_opportunity ON opportunity_events (opportunity_id, created_at DESC);
CREATE INDEX idx_opportunity_events_company ON opportunity_events (company_id, type, created_at);

-- Aproveita o histórico de etapas que já existe.
DO $$
DECLARE c RECORD;
BEGIN
    FOR c IN SELECT id FROM companies LOOP
        PERFORM set_config('app.current_company_id', c.id::text, true);
        INSERT INTO opportunity_events (company_id, opportunity_id, type, from_value, to_value, from_stage_id,
                                        to_stage_id, note, actor_id, actor_name, created_at)
        SELECT c.id, o.id, h.type, sf.name, st.name, h.from_stage_id, h.to_stage_id,
               CASE WHEN h.type = 'LOST' THEN o.loss_reason
                    WHEN h.type = 'STAGE' AND h.note NOT LIKE 'Avançou para %' AND h.note NOT LIKE 'Regrediu para %'
                    THEN h.note END,
               u.id, NULLIF(TRIM(CONCAT_WS(' ', u.first_name, u.last_name)), ''), h.changed_at
          FROM (SELECT x.*, CASE WHEN x.from_stage_id IS NULL THEN 'CREATED'
                                 WHEN x.from_stage_id <> x.to_stage_id THEN 'STAGE'
                                 WHEN x.note LIKE 'Oportunidade perdida%' THEN 'LOST'
                                 ELSE 'WON' END AS type
                  FROM opportunity_history x) h
          JOIN opportunities o ON o.id = h.opportunity_id AND o.company_id = c.id
          LEFT JOIN stages sf ON sf.id = h.from_stage_id
          LEFT JOIN stages st ON st.id = h.to_stage_id
          LEFT JOIN users u ON u.id = h.changed_by;
    END LOOP;
    PERFORM set_config('app.current_company_id', '', true);
END $$;

DO $$
DECLARE t TEXT;
BEGIN
    FOREACH t IN ARRAY ARRAY['opportunity_reasons', 'opportunity_events'] LOOP
        EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', t);
        EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t);
        EXECUTE format('CREATE POLICY tenant_isolation_policy ON %I USING (company_id = app.current_tenant_id()) '
                       'WITH CHECK (company_id = app.current_tenant_id())', t);
        EXECUTE format('GRANT SELECT, INSERT, UPDATE, DELETE ON %I TO crm_app', t);
    END LOOP;
END $$;
