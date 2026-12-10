-- V182__task_type_and_conversation.sql
-- Tipo da atividade e conversa de origem. As tarefas que já existem ficam como INTERNAL.
ALTER TABLE tasks
    ADD COLUMN type            VARCHAR(20) NOT NULL DEFAULT 'INTERNAL'
        CONSTRAINT chk_tasks_type CHECK (type IN ('INTERNAL', 'CALL', 'MESSAGE', 'MEETING', 'PROPOSAL')),
    ADD COLUMN conversation_id UUID REFERENCES omnichannel_conversations (id) ON DELETE SET NULL;

CREATE INDEX idx_tasks_conversation_id ON tasks (conversation_id) WHERE conversation_id IS NOT NULL;
CREATE INDEX idx_tasks_company_open_due ON tasks (company_id, due_at) WHERE status IN ('PENDING', 'IN_PROGRESS');
