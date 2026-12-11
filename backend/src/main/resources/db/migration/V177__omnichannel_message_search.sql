-- V177__omnichannel_message_search.sql
-- Busca nas mensagens de todas as conversas, sem diferenciar acento nem maiúscula.
-- Não usa a extensão unaccent: ela pode não estar disponível e não é IMMUTABLE (exigido no índice).
CREATE OR REPLACE FUNCTION app.fold_text(value TEXT)
RETURNS TEXT LANGUAGE sql IMMUTABLE PARALLEL SAFE
AS $$
    SELECT translate(lower(coalesce(value, '')),
                     'áàâãäéèêëíìîïóòôõöúùûüçñ',
                     'aaaaaeeeeiiiiooooouuuucn')
$$;
REVOKE ALL ON FUNCTION app.fold_text(TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.fold_text(TEXT) TO crm_app;

CREATE INDEX idx_omnichannel_messages_text
    ON omnichannel_messages USING GIN (to_tsvector('portuguese', app.fold_text(body)));
CREATE INDEX idx_omnichannel_messages_company_created
    ON omnichannel_messages (company_id, created_at DESC);
