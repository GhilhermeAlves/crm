-- V191__sales_playbooks.sql
-- Manual de vendas do funil: o que perguntar e cumprir em cada etapa, objeções, casos e ofertas.
-- Funil sem linha aqui = manual vazio, e nada bloqueia.
CREATE TABLE sales_playbooks (
    pipeline_id UUID PRIMARY KEY REFERENCES pipelines (id) ON DELETE CASCADE,
    company_id  UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    -- Muda a cada gravação: quem abriu uma versão antiga não apaga o que outra pessoa escreveu.
    version     INTEGER NOT NULL DEFAULT 1,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_sales_playbooks_company ON sales_playbooks (company_id);

CREATE TABLE playbook_items (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id   UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    pipeline_id  UUID NOT NULL REFERENCES sales_playbooks (pipeline_id) ON DELETE CASCADE,
    -- Só perguntas e passos são de uma etapa.
    stage_id     UUID REFERENCES stages (id) ON DELETE CASCADE,
    kind         VARCHAR(10) NOT NULL
                 CONSTRAINT chk_playbook_items_kind CHECK (kind IN ('QUESTION', 'STEP', 'OBJECTION', 'CASE', 'OFFER')),
    title        VARCHAR(200),
    body         TEXT NOT NULL,
    required     BOOLEAN NOT NULL DEFAULT FALSE,
    starts_on    DATE,
    ends_on      DATE,
    position     INTEGER NOT NULL,
    CONSTRAINT chk_playbook_items_stage CHECK ((kind IN ('QUESTION', 'STEP')) = (stage_id IS NOT NULL))
);
CREATE INDEX idx_playbook_items_pipeline ON playbook_items (pipeline_id, position);
CREATE INDEX idx_playbook_items_stage ON playbook_items (stage_id);

-- Passos cumpridos em cada oportunidade.
CREATE TABLE opportunity_checklist (
    opportunity_id UUID NOT NULL REFERENCES opportunities (id) ON DELETE CASCADE,
    item_id        UUID NOT NULL REFERENCES playbook_items (id) ON DELETE CASCADE,
    company_id     UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    done_by        UUID REFERENCES users (id) ON DELETE SET NULL,
    done_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (opportunity_id, item_id)
);
CREATE INDEX idx_opportunity_checklist_item ON opportunity_checklist (item_id);

DO $$
DECLARE t TEXT;
BEGIN
    FOREACH t IN ARRAY ARRAY['sales_playbooks', 'playbook_items', 'opportunity_checklist'] LOOP
        EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', t);
        EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t);
        EXECUTE format('CREATE POLICY tenant_isolation_policy ON %I USING (company_id = app.current_tenant_id()) '
                       'WITH CHECK (company_id = app.current_tenant_id())', t);
        EXECUTE format('GRANT SELECT, INSERT, UPDATE, DELETE ON %I TO crm_app', t);
    END LOOP;
END $$;
