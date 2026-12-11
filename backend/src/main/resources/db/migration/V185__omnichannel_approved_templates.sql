-- V185__omnichannel_approved_templates.sql
-- Modelos aprovados pela Meta. Ficam na mesma tabela dos modelos da empresa; os que têm canal
-- vêm da Meta e não são editados aqui.
ALTER TABLE message_templates
    ADD COLUMN channel_id  UUID REFERENCES omnichannel_channels (id) ON DELETE CASCADE,
    ADD COLUMN language    VARCHAR(20),
    ADD COLUMN category    VARCHAR(30),
    ADD COLUMN meta_status VARCHAR(30),
    -- Falso quando o modelo usa recurso que ainda não enviamos (imagem no topo, link variável...).
    ADD COLUMN sendable    BOOLEAN NOT NULL DEFAULT TRUE;
CREATE UNIQUE INDEX uq_message_templates_channel_name_language
    ON message_templates (channel_id, name, language) WHERE channel_id IS NOT NULL;

-- Último pedido de atualização da lista, por canal. Quem conversa com a Meta é um job.
CREATE TABLE omnichannel_template_syncs (
    channel_id    UUID PRIMARY KEY REFERENCES omnichannel_channels (id) ON DELETE CASCADE,
    company_id    UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    state         VARCHAR(10) NOT NULL
        CONSTRAINT ck_omnichannel_template_syncs_state CHECK (state IN ('REQUESTED', 'DONE', 'FAILED')),
    requested_at  TIMESTAMP NOT NULL,
    finished_at   TIMESTAMP,
    error         VARCHAR(300)
);
CREATE INDEX idx_omnichannel_template_syncs_company ON omnichannel_template_syncs (company_id);

-- Modelo usado em uma mensagem enviada. Guarda o que foi enviado, mesmo que o modelo mude depois.
CREATE TABLE omnichannel_message_templates (
    message_id  UUID PRIMARY KEY REFERENCES omnichannel_messages (id) ON DELETE CASCADE
        DEFERRABLE INITIALLY DEFERRED,
    company_id  UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    name        VARCHAR(120) NOT NULL,
    language    VARCHAR(20) NOT NULL,
    parameters  TEXT NOT NULL
);
CREATE INDEX idx_omnichannel_message_templates_company ON omnichannel_message_templates (company_id);

ALTER TABLE omnichannel_template_syncs ENABLE ROW LEVEL SECURITY;
ALTER TABLE omnichannel_template_syncs FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON omnichannel_template_syncs
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON omnichannel_template_syncs TO crm_app;

ALTER TABLE omnichannel_message_templates ENABLE ROW LEVEL SECURITY;
ALTER TABLE omnichannel_message_templates FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON omnichannel_message_templates
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON omnichannel_message_templates TO crm_app;

-- Canais a atualizar, de TODAS as empresas (job sem contexto de empresa, padrão V073): os pedidos
-- e os que não são atualizados há um dia, porque a Meta pode pausar um modelo.
CREATE OR REPLACE FUNCTION app.omnichannel_due_template_syncs(p_stale_before TIMESTAMP, p_limit INT)
RETURNS TABLE(channel_id UUID, company_id UUID)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT s.channel_id, s.company_id
      FROM omnichannel_template_syncs s
     WHERE s.state = 'REQUESTED' OR s.finished_at < p_stale_before
     ORDER BY s.state = 'REQUESTED' DESC, s.requested_at
     LIMIT p_limit;
$$;
REVOKE ALL ON FUNCTION app.omnichannel_due_template_syncs(TIMESTAMP, INT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.omnichannel_due_template_syncs(TIMESTAMP, INT) TO crm_app;
