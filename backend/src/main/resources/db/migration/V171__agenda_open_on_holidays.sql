-- V171__agenda_open_on_holidays.sql
-- Empresa que atende em feriados nacionais (ex.: 24h): a agenda não fecha nesses dias
-- e o agente não diz que não há atendimento. Padrão: fecha (comportamento anterior).
ALTER TABLE agenda_settings ADD COLUMN open_on_holidays BOOLEAN NOT NULL DEFAULT FALSE;
