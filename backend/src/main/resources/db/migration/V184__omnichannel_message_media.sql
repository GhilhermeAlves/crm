-- V184__omnichannel_message_media.sql
-- Arquivos das conversas. O conteúdo fica em storage_objects e conta na cota da empresa,
-- mas não aparece na lista de arquivos dela.
ALTER TABLE storage_objects ADD COLUMN conversation_media BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE omnichannel_message_media (
    -- Adiada até o commit: a mensagem e o arquivo são gravados juntos, em qualquer ordem.
    message_id         UUID PRIMARY KEY REFERENCES omnichannel_messages (id) ON DELETE CASCADE
        DEFERRABLE INITIALLY DEFERRED,
    company_id         UUID NOT NULL REFERENCES companies (id) ON DELETE CASCADE,
    -- Id do arquivo na Meta; na Evolution, o arquivo é baixado pelo id da mensagem.
    provider_media_id  VARCHAR(255),
    storage_object_id  UUID REFERENCES storage_objects (id) ON DELETE SET NULL,
    file_name          VARCHAR(255),
    mime_type          VARCHAR(120),
    size_bytes         BIGINT,
    caption            TEXT,
    status             VARCHAR(12) NOT NULL DEFAULT 'PENDING'
        CONSTRAINT ck_omnichannel_message_media_status
            CHECK (status IN ('PENDING', 'STORED', 'TOO_LARGE', 'NO_SPACE', 'UNAVAILABLE')),
    created_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_omnichannel_message_media_company ON omnichannel_message_media (company_id);
CREATE INDEX idx_omnichannel_message_media_storage ON omnichannel_message_media (storage_object_id);

ALTER TABLE omnichannel_message_media ENABLE ROW LEVEL SECURITY;
ALTER TABLE omnichannel_message_media FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation_policy ON omnichannel_message_media
    USING (company_id = app.current_tenant_id()) WITH CHECK (company_id = app.current_tenant_id());
GRANT SELECT, INSERT, UPDATE, DELETE ON omnichannel_message_media TO crm_app;
