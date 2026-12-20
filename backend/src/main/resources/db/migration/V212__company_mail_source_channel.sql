-- V212__company_mail_source_channel.sql
-- A conta que envia os e-mails do sistema (convites, formulários, redefinição de
-- senha) passa a vir do canal de e-mail conectado em Conexões › Canais. A coluna
-- diz de qual canal ela veio; nula = conta cadastrada antes, na página antiga.
-- A tabela já tem RLS por empresa (V116) e GRANT para crm_app; coluna nova não
-- muda nada disso.

ALTER TABLE company_mail_settings
    ADD COLUMN source_channel_id UUID REFERENCES omnichannel_channels(id) ON DELETE SET NULL;
