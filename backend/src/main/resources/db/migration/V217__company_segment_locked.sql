-- =============================================================================
-- V217 — A especialidade da empresa nunca muda (regra de 2026-12-19).
-- Ela é escolhida no cadastro; outra especialidade exige outra empresa. Antes, a tela de Módulos trocava
-- companies.segment e a mesma empresa juntava dados de especialidades diferentes (V210 só os escondia).
--
-- Exceção única: a empresa da plataforma (PG AUTOMAÇÃO), segment_locked = false.
--
-- O cadastro grava a empresa e, em seguida, a especialidade escolhida, na MESMA transação (INSERT pelo
-- JPA, UPDATE de segment pelo CompanyModulesJdbcRepository). Por isso a troca é aceita quando a linha
-- da empresa foi criada pela transação atual: xmin da linha = id da transação corrente.
-- segment_locked só pode ser mudado por superusuário (o crm_app não destrava empresa nenhuma).
-- =============================================================================

ALTER TABLE companies ADD COLUMN segment_locked BOOLEAN NOT NULL DEFAULT TRUE;

UPDATE companies SET segment_locked = FALSE WHERE id = 'c8e94868-274b-43b3-9605-783b7dbbea25';

CREATE OR REPLACE FUNCTION app.lock_company_segment()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.segment_locked IS DISTINCT FROM OLD.segment_locked
       AND NOT (SELECT rolsuper FROM pg_roles WHERE rolname = current_user) THEN
        RAISE EXCEPTION 'Só o administrador do banco pode destravar a especialidade de uma empresa.'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF OLD.segment_locked
       AND NEW.segment IS DISTINCT FROM OLD.segment
       AND OLD.xmin::text <> (txid_current() % 4294967296)::text THEN
        RAISE EXCEPTION 'A especialidade da empresa não pode ser alterada. Para atender outra especialidade, cadastre outra empresa.'
            USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION app.lock_company_segment() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.lock_company_segment() TO crm_app;

CREATE TRIGGER trg_company_segment_locked
    BEFORE UPDATE OF segment, segment_locked ON companies
    FOR EACH ROW EXECUTE FUNCTION app.lock_company_segment();
