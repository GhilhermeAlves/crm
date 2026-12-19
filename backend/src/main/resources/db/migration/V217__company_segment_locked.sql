-- =============================================================================
-- V217 — A especialidade da empresa nunca muda (regra de 2026-12-19).
-- Ela é escolhida no cadastro; outra especialidade exige outra empresa. Antes, a tela de Módulos trocava
-- companies.segment e a mesma empresa juntava dados de especialidades diferentes (V210 só os escondia).
--
-- O cadastro grava a empresa e, em seguida, a especialidade escolhida, na MESMA transação (INSERT pelo
-- JPA, UPDATE de segment pelo CompanyModulesJdbcRepository). Por isso a troca só é aceita quando a linha
-- da empresa foi criada pela transação atual: xmin da linha = id da transação corrente.
-- Vale também para quem acessa o banco direto (inclusive superusuário), pois é um trigger.
-- =============================================================================

CREATE OR REPLACE FUNCTION app.lock_company_segment()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.segment IS DISTINCT FROM OLD.segment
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
    BEFORE UPDATE OF segment ON companies
    FOR EACH ROW EXECUTE FUNCTION app.lock_company_segment();
