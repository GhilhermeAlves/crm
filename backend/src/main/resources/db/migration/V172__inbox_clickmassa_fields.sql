-- V172__inbox_clickmassa_fields.sql
-- Inbox no layout ClickMassa (Fase 2): dono, fila, tempos de espera e origem das mensagens.

ALTER TABLE omnichannel_conversations
    ADD COLUMN assignee_id       UUID REFERENCES users (id) ON DELETE SET NULL,
    ADD COLUMN queue_name        VARCHAR(80),
    ADD COLUMN waiting_since     TIMESTAMP,
    ADD COLUMN first_response_at TIMESTAMP,
    ADD COLUMN snoozed_until     TIMESTAMP,
    ADD COLUMN is_group          BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX idx_omnichannel_conversations_assignee ON omnichannel_conversations (assignee_id);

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
