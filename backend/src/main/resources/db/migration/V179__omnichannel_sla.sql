-- V179__omnichannel_sla.sql
-- Prazos de resposta. Sem política ativa, nada muda: nenhum prazo é calculado.
CREATE TABLE omnichannel_sla_policies (
    id                            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id                    UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    -- Sem setor = padrão da empresa, usado por quem não tem política própria.
    queue_id                      UUID REFERENCES omnichannel_queues (id) ON DELETE CASCADE,
    enabled                       BOOLEAN NOT NULL,
    first_attention_minutes       INT,
    first_critical_minutes        INT,
    resolution_attention_minutes  INT,
    resolution_critical_minutes   INT,
    -- FALSE = conta as horas corridas.
    business_hours                BOOLEAN NOT NULL,
    work_start                    TIME NOT NULL,
    work_end                      TIME NOT NULL,
    -- Dias da semana ISO (1 = segunda), como "1,2,3,4,5".
    work_days                     VARCHAR(13) NOT NULL,
    count_with_assistant          BOOLEAN NOT NULL,
    -- Protocolos abertos antes disso não ganham prazo (não nascem atrasados).
    active_since                  TIMESTAMP NOT NULL,
    updated_at                    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uq_omnichannel_sla_policies_default ON omnichannel_sla_policies (company_id) WHERE queue_id IS NULL;
CREATE UNIQUE INDEX uq_omnichannel_sla_policies_queue ON omnichannel_sla_policies (company_id, queue_id)
    WHERE queue_id IS NOT NULL;

ALTER TABLE omnichannel_sla_policies ENABLE ROW LEVEL SECURITY;
ALTER TABLE omnichannel_sla_policies FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON omnichannel_sla_policies
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON omnichannel_sla_policies TO crm_app;

ALTER TABLE omnichannel_tickets
    -- Primeira resposta de uma pessoa neste protocolo (a do assistente não conta).
    ADD COLUMN first_responded_at       TIMESTAMP,
    ADD COLUMN sla_paused_since         TIMESTAMP,
    -- Tempo de pausa já encerrado, medido no calendário da política.
    ADD COLUMN sla_paused_seconds       BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN first_attention_at       TIMESTAMP,
    ADD COLUMN first_critical_at        TIMESTAMP,
    ADD COLUMN resolution_attention_at  TIMESTAMP,
    ADD COLUMN resolution_critical_at   TIMESTAMP,
    -- Maior nível já avisado: 0 = no prazo, 1 = atenção, 2 = crítico.
    ADD COLUMN first_level              SMALLINT NOT NULL DEFAULT 0,
    ADD COLUMN resolution_level         SMALLINT NOT NULL DEFAULT 0;

-- Empresas com prazo ativo (job sem contexto de empresa, padrão V073).
CREATE OR REPLACE FUNCTION app.omnichannel_sla_companies()
RETURNS TABLE(company_id UUID)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT DISTINCT p.company_id FROM omnichannel_sla_policies p WHERE p.enabled;
$$;
REVOKE ALL ON FUNCTION app.omnichannel_sla_companies() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.omnichannel_sla_companies() TO crm_app;
