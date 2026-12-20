-- Cooldown de 60 min deixava o agente responder só uma vez por hora em cada conversa.
-- Mensagens seguidas já são agrupadas pelo processador; o padrão passa a ser 0 para empresas novas.
-- Empresas existentes mantêm o valor que configuraram.
ALTER TABLE agent_config ALTER COLUMN cooldown_minutes SET DEFAULT 0;
