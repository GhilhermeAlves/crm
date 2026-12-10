-- V173__channel_ignore_groups.sql
-- Mensagens de grupo do WhatsApp: ignoradas por padrão. Com a opção desligada, elas
-- aparecem no Inbox, mas IA, fluxos e follow-ups nunca respondem em grupo.
ALTER TABLE omnichannel_channels
    ADD COLUMN ignore_groups BOOLEAN NOT NULL DEFAULT TRUE;
