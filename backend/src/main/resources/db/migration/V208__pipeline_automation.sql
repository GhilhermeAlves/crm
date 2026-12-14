-- V208__pipeline_automation.sql
-- Movimentação automática do negócio aberto do contato a partir da agenda, do orçamento e do
-- financeiro. Sem linha ou com enabled = false, nada muda. Etapa nula = não move nesse evento.
CREATE TABLE pipeline_automation (
    pipeline_id               UUID PRIMARY KEY REFERENCES pipelines (id) ON DELETE CASCADE,
    company_id                UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    enabled                   BOOLEAN NOT NULL DEFAULT FALSE,
    appointment_stage_id      UUID REFERENCES stages (id) ON DELETE SET NULL,
    attended_stage_id         UUID REFERENCES stages (id) ON DELETE SET NULL,
    no_show_stage_id          UUID REFERENCES stages (id) ON DELETE SET NULL,
    -- Falta: marca o negócio como perdido em vez de mover.
    no_show_mark_lost         BOOLEAN NOT NULL DEFAULT FALSE,
    budget_approved_stage_id  UUID REFERENCES stages (id) ON DELETE SET NULL,
    budget_updates_value      BOOLEAN NOT NULL DEFAULT TRUE,
    won_on_payment            BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at                TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_pipeline_automation_company ON pipeline_automation (company_id) WHERE enabled;

-- Idempotência: cada fato (ex.: "appointment:<id>:NO_SHOW") age no máximo uma vez.
CREATE TABLE pipeline_automation_log (
    company_id   UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    event_key    VARCHAR(200) NOT NULL,
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (company_id, event_key)
);

-- Passos das sequências de follow-up: atraso desde o passo anterior (ou desde a aplicação) e texto.
CREATE TABLE followup_sequence_steps (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id     UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    sequence_id    UUID NOT NULL REFERENCES followup_sequences (id) ON DELETE CASCADE,
    position       INTEGER NOT NULL,
    delay_minutes  INTEGER NOT NULL CONSTRAINT chk_followup_steps_delay CHECK (delay_minutes BETWEEN 0 AND 525600),
    message        TEXT NOT NULL,
    CONSTRAINT uq_followup_steps_position UNIQUE (sequence_id, position)
);

DO $$
DECLARE t TEXT;
BEGIN
    FOREACH t IN ARRAY ARRAY['pipeline_automation', 'pipeline_automation_log', 'followup_sequence_steps']
    LOOP
        EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', t);
        EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t);
        EXECUTE format('CREATE POLICY tenant_isolation_policy ON %I '
                    || 'USING (company_id = app.current_tenant_id()) '
                    || 'WITH CHECK (company_id = app.current_tenant_id())', t);
        EXECUTE format('GRANT SELECT, INSERT, UPDATE, DELETE ON %I TO crm_app', t);
    END LOOP;
END $$;

-- Gatilho "Negócio parado" (OPPORTUNITY_STALLED): horas sem movimentação na mesma etapa.
ALTER TABLE workflows ADD COLUMN stalled_after_hours INTEGER
    CONSTRAINT chk_workflows_stalled_hours CHECK (stalled_after_hours IS NULL OR stalled_after_hours BETWEEN 1 AND 8760);
