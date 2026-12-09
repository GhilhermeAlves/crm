-- V172__inbox_clickmassa_fields.sql
-- Inbox no layout ClickMassa (Fase 2): filas, dono, tempos de espera e origem das mensagens.

-- Filas (setores) de atendimento por empresa.
CREATE TABLE omnichannel_queues (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id  UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    name        VARCHAR(80) NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX uq_omnichannel_queues_company_name ON omnichannel_queues (company_id, LOWER(name));

ALTER TABLE omnichannel_queues ENABLE ROW LEVEL SECURITY;
ALTER TABLE omnichannel_queues FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON omnichannel_queues
    USING (company_id = app.current_tenant_id())
    WITH CHECK (company_id = app.current_tenant_id());

GRANT SELECT, INSERT, UPDATE, DELETE ON omnichannel_queues TO crm_app;

ALTER TABLE omnichannel_conversations
    ADD COLUMN assignee_id       UUID REFERENCES users (id) ON DELETE SET NULL,
    ADD COLUMN queue_id          UUID REFERENCES omnichannel_queues (id) ON DELETE SET NULL,
    ADD COLUMN waiting_since     TIMESTAMP,
    ADD COLUMN first_response_at TIMESTAMP,
    ADD COLUMN snoozed_until     TIMESTAMP,
    ADD COLUMN is_group          BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX idx_omnichannel_conversations_assignee ON omnichannel_conversations (assignee_id);
CREATE INDEX idx_omnichannel_conversations_queue ON omnichannel_conversations (queue_id);

ALTER TABLE omnichannel_messages
    ADD COLUMN origin      VARCHAR(10),
    ADD COLUMN sender_name VARCHAR(120);

-- Origem das mensagens antigas: recebidas = contato; enviadas pela IA = IA;
-- pela equipe = atendente; enviadas sem autoria (follow-ups e afins) = fluxo.
UPDATE omnichannel_messages SET origin = CASE
    WHEN direction = 'INBOUND' THEN 'CONTACT'
    WHEN sent_by = 'AI'        THEN 'AI'
    WHEN sent_by = 'HUMAN'     THEN 'AGENT'
    ELSE 'FLOW'
END;

ALTER TABLE omnichannel_messages ALTER COLUMN origin SET NOT NULL;
ALTER TABLE omnichannel_messages ALTER COLUMN origin SET DEFAULT 'SYSTEM';
ALTER TABLE omnichannel_messages
    ADD CONSTRAINT chk_omnichannel_messages_origin
        CHECK (origin IN ('CONTACT', 'AGENT', 'AI', 'FLOW', 'SYSTEM'));

-- Primeira resposta: primeira mensagem enviada da conversa.
UPDATE omnichannel_conversations c
   SET first_response_at = (SELECT MIN(m.created_at)
                              FROM omnichannel_messages m
                             WHERE m.conversation_id = c.id AND m.direction = 'OUTBOUND');

-- Esperando resposta: conversas abertas cuja última mensagem foi do contato.
UPDATE omnichannel_conversations c
   SET waiting_since = last.created_at
  FROM (SELECT DISTINCT ON (conversation_id) conversation_id, direction, created_at
          FROM omnichannel_messages
         ORDER BY conversation_id, created_at DESC) last
 WHERE last.conversation_id = c.id
   AND last.direction = 'INBOUND'
   AND c.status = 'OPEN';
