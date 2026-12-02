-- ===========================================================================
-- V169 — Fuso do sistema passa a ser America/Sao_Paulo (horário de Brasília).
--
-- Até aqui a JVM rodava em UTC: os carimbos LocalDateTime (created_at, updated_at,
-- sent_at, approved_at...) e os Instant gravados em colunas TIMESTAMP (sem fuso)
-- ficavam no relógio UTC e apareciam 3 h adiantados na tela. A partir desta versão a
-- JVM (e a sessão JDBC) roda em Brasília; esta migration traz os registros antigos
-- para o mesmo relógio (−3 h; o Brasil não tem horário de verão desde 2019).
--
-- Ficam de fora as colunas digitadas pelo usuário no horário local (já corretas):
--   tasks.due_at, followups.execute_at, opportunities.expected_close_date.
-- Colunas TIMESTAMPTZ não mudam (guardam o instante, independem do fuso).
-- Gatilhos de usuário (updated_at automático, sincronização de pessoas) ficam
-- desligados durante o ajuste; RLS FORCE é suspenso e restaurado tabela a tabela.
-- ===========================================================================
DO $$
DECLARE
    r RECORD;
    was_forced BOOLEAN;
BEGIN
    FOR r IN
        SELECT c.table_name,
               string_agg(format('%1$I = %1$I - INTERVAL ''3 hours''', c.column_name), ', ') AS sets
        FROM information_schema.columns c
        JOIN information_schema.tables t
          ON t.table_schema = c.table_schema AND t.table_name = c.table_name
        WHERE c.table_schema = current_schema()
          AND t.table_type = 'BASE TABLE'
          AND c.data_type = 'timestamp without time zone'
          AND c.table_name <> 'flyway_schema_history'
          AND (c.table_name, c.column_name) NOT IN (
                ('tasks', 'due_at'),
                ('followups', 'execute_at'),
                ('opportunities', 'expected_close_date'))
        GROUP BY c.table_name
        ORDER BY c.table_name
    LOOP
        SELECT relforcerowsecurity INTO was_forced
        FROM pg_class WHERE oid = format('%I.%I', current_schema(), r.table_name)::regclass;

        IF was_forced THEN
            EXECUTE format('ALTER TABLE %I NO FORCE ROW LEVEL SECURITY', r.table_name);
        END IF;
        EXECUTE format('ALTER TABLE %I DISABLE TRIGGER USER', r.table_name);

        EXECUTE format('UPDATE %I SET %s', r.table_name, r.sets);

        EXECUTE format('ALTER TABLE %I ENABLE TRIGGER USER', r.table_name);
        IF was_forced THEN
            EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', r.table_name);
        END IF;
    END LOOP;
END $$;
