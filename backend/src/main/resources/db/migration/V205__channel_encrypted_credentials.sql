-- V205__channel_encrypted_credentials.sql
-- Módulo Conexões (Fase 1): credencial do canal cifrada por empresa e fluxo do bot.
--   * encrypted_credentials — token/credenciais cifrados com TenantSecretCipher
--     (AES-256-GCM, formato "v1:..."). Tem prioridade sobre secrets_ref, que fica
--     como legado (nome de variável de ambiente) até todos os canais migrarem.
--   * bot_flow_id — fluxo de atendimento escolhido para o canal.
-- A RLS (tenant_isolation_policy) e os GRANTs da tabela já valem para as colunas novas.
ALTER TABLE omnichannel_channels
    ADD COLUMN encrypted_credentials TEXT NULL,
    ADD COLUMN bot_flow_id UUID NULL REFERENCES omnichannel_flows (id) ON DELETE SET NULL;

