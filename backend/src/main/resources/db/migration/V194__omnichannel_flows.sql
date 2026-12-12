-- V194__omnichannel_flows.sql
-- Fluxos de conversa: passos em ordem (mensagem, espera, setor, responsável, Léo, finalizar)
-- disparados por um atendente dentro da conversa.
CREATE TABLE omnichannel_flows (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id     UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    name           VARCHAR(120) NOT NULL,
    -- Se o cliente responder, o fluxo para (não atropela a conversa).
    stop_on_reply  BOOLEAN NOT NULL DEFAULT TRUE,
    steps          JSONB NOT NULL,
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_omnichannel_flows_company ON omnichannel_flows (company_id);

ALTER TABLE omnichannel_flows ENABLE ROW LEVEL SECURITY;
ALTER TABLE omnichannel_flows FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON omnichannel_flows
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON omnichannel_flows TO crm_app;

-- Uma execução guarda a cópia dos passos: editar o fluxo não muda o que já está rodando.
CREATE TABLE omnichannel_flow_runs (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id       UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    flow_id          UUID REFERENCES omnichannel_flows (id) ON DELETE SET NULL,
    conversation_id  UUID NOT NULL REFERENCES omnichannel_conversations (id) ON DELETE CASCADE,
    flow_name        VARCHAR(120) NOT NULL,
    steps            JSONB NOT NULL,
    stop_on_reply    BOOLEAN NOT NULL,
    step_index       INT NOT NULL DEFAULT 0,
    next_run_at      TIMESTAMP,
    -- RUNNING, DONE, CANCELED, FAILED
    status           VARCHAR(10) NOT NULL DEFAULT 'RUNNING',
    last_error       VARCHAR(255),
    started_by       UUID REFERENCES users (id) ON DELETE SET NULL,
    started_by_name  VARCHAR(255),
    created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at      TIMESTAMP
);
CREATE INDEX idx_omnichannel_flow_runs_conversation ON omnichannel_flow_runs (company_id, conversation_id);
CREATE INDEX idx_omnichannel_flow_runs_due ON omnichannel_flow_runs (next_run_at) WHERE status = 'RUNNING';
-- Um fluxo por vez em cada conversa.
CREATE UNIQUE INDEX uq_omnichannel_flow_runs_running ON omnichannel_flow_runs (conversation_id)
    WHERE status = 'RUNNING';

ALTER TABLE omnichannel_flow_runs ENABLE ROW LEVEL SECURITY;
ALTER TABLE omnichannel_flow_runs FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON omnichannel_flow_runs
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON omnichannel_flow_runs TO crm_app;

-- Execuções na hora do próximo passo, de TODAS as empresas (job sem contexto de empresa, padrão V180).
CREATE OR REPLACE FUNCTION app.omnichannel_due_flow_runs(p_now TIMESTAMP, p_limit INT)
RETURNS TABLE(id UUID, company_id UUID)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT r.id, r.company_id
      FROM omnichannel_flow_runs r
     WHERE r.status = 'RUNNING' AND r.next_run_at <= p_now
     ORDER BY r.next_run_at
     LIMIT p_limit;
$$;
REVOKE ALL ON FUNCTION app.omnichannel_due_flow_runs(TIMESTAMP, INT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.omnichannel_due_flow_runs(TIMESTAMP, INT) TO crm_app;
