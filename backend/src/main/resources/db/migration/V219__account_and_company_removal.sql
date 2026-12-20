-- =============================================================================
-- V219 — Exclusão de usuário e de empresa que libera o e-mail (2026-12-19).
--
-- Antes: excluir usuário só marcava deleted_at; o e-mail (users.email é UNIQUE)
-- ficava preso e o convite tratava a pessoa como "já tem conta". Excluir empresa
-- apagava memberships, mas deixava os usuários dela sem empresa e com o e-mail
-- preso; e as tabelas de tricologia (FK NO ACTION) impediam a exclusão.
--
-- Agora:
--   * app.release_user(usuário, empresa): tira o usuário da empresa. Se ele
--     continua ativo em outra empresa, passa a usar essa; se não, a conta é
--     encerrada: o e-mail vai para users.deleted_email e o campo email recebe um
--     endereço inválido único, liberando o original para um novo cadastro.
--     Devolve o keycloak_sub da conta encerrada (o app apaga o login).
--   * app.delete_company(empresa): só o dono do CRM; aplica release_user a
--     todos os usuários da empresa e apaga a empresa. Devolve os keycloak_sub.
--   * FKs de tricologia para companies passam a ON DELETE CASCADE.
--
-- As funções são SECURITY DEFINER (users/memberships/user_roles têm RLS FORCE
-- por empresa) e conferem quem chama: a própria empresa ou o dono do CRM.
-- =============================================================================

SET lock_timeout = '5s';

-- 1. FKs que impediam apagar a empresa (NO ACTION) passam a CASCADE.
DO $$
DECLARE
    fk record;
BEGIN
    FOR fk IN
        SELECT c.conname, c.conrelid::regclass AS tbl, pg_get_constraintdef(c.oid) AS def
          FROM pg_constraint c
         WHERE c.contype = 'f'
           AND c.confrelid = 'companies'::regclass
           AND c.confdeltype = 'a'
    LOOP
        EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', fk.tbl, fk.conname);
        EXECUTE format('ALTER TABLE %s ADD CONSTRAINT %I %s ON DELETE CASCADE', fk.tbl, fk.conname, fk.def);
    END LOOP;
END $$;

-- 1b. Imagens de tricoscopia -> arquivo era RESTRICT (checado na hora, linha a linha): ao apagar a
--     empresa, o arquivo pode sair antes da imagem e travar tudo. NO ACTION confere só no fim do
--     comando: apagar só o arquivo continua proibido, mas a empresa inteira sai junto.
DO $$
DECLARE
    fk record;
BEGIN
    FOR fk IN
        SELECT c.conname, c.conrelid::regclass AS tbl, pg_get_constraintdef(c.oid) AS def
          FROM pg_constraint c
         WHERE c.contype = 'f'
           AND c.conrelid = 'patient_trichoscopy_images'::regclass
           AND c.confrelid = 'storage_objects'::regclass
           AND c.confdeltype = 'r'
    LOOP
        EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', fk.tbl, fk.conname);
        EXECUTE format('ALTER TABLE %s ADD CONSTRAINT %I %s', fk.tbl, fk.conname,
                       replace(fk.def, 'ON DELETE RESTRICT', ''));
    END LOOP;
END $$;

-- 2. E-mail original da conta encerrada (o campo email fica com um endereço inválido único).
ALTER TABLE users ADD COLUMN IF NOT EXISTS deleted_email varchar(255);

-- 3. Tira o usuário de uma empresa; encerra a conta se não sobrar nenhuma.
CREATE OR REPLACE FUNCTION app.release_user(p_user uuid, p_company uuid)
RETURNS text
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_other uuid;
    v_sub   text;
BEGIN
    IF p_company IS DISTINCT FROM app.current_tenant_id() AND NOT app.is_platform_admin() THEN
        RAISE EXCEPTION 'Sem permissão para excluir usuários desta empresa.'
            USING ERRCODE = 'insufficient_privilege';
    END IF;

    UPDATE memberships SET status = 'REMOVED', updated_at = now()
     WHERE user_id = p_user AND company_id = p_company AND status <> 'REMOVED';
    DELETE FROM user_roles WHERE user_id = p_user AND company_id = p_company;

    SELECT m.company_id INTO v_other
      FROM memberships m
     WHERE m.user_id = p_user AND m.status = 'ACTIVE' AND m.company_id <> p_company
     ORDER BY m.joined_at
     LIMIT 1;

    IF v_other IS NOT NULL THEN
        UPDATE users SET company_id = v_other, updated_at = now()
         WHERE id = p_user AND company_id = p_company;
        RETURN NULL;
    END IF;

    SELECT keycloak_sub INTO v_sub FROM users WHERE id = p_user;

    UPDATE users
       SET deleted_email = email,
           email         = 'excluido-' || id || '@excluido.invalid',
           keycloak_sub  = NULL,
           invite_token  = NULL,
           is_active     = false,
           deleted_at    = COALESCE(deleted_at, now()),
           updated_at    = now()
     WHERE id = p_user
       AND email <> 'excluido-' || id || '@excluido.invalid';

    RETURN v_sub;
END;
$$;

-- 4. Exclui a empresa (só o dono do CRM, nunca a empresa em que está logado).
CREATE OR REPLACE FUNCTION app.delete_company(p_company uuid)
RETURNS SETOF text
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_user uuid;
    v_sub  text;
BEGIN
    IF NOT app.is_platform_admin() THEN
        RAISE EXCEPTION 'Somente o dono do CRM exclui empresas.'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
    IF p_company = app.current_tenant_id() THEN
        RAISE EXCEPTION 'Não é possível excluir a empresa em que você está.'
            USING ERRCODE = 'check_violation';
    END IF;

    FOR v_user IN
        SELECT id FROM users WHERE company_id = p_company
        UNION
        SELECT user_id FROM memberships WHERE company_id = p_company
    LOOP
        v_sub := app.release_user(v_user, p_company);
        IF v_sub IS NOT NULL THEN
            RETURN NEXT v_sub;
        END IF;
    END LOOP;

    DELETE FROM companies WHERE id = p_company;
END;
$$;

REVOKE ALL ON FUNCTION app.release_user(uuid, uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION app.delete_company(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app.release_user(uuid, uuid) TO crm_app;
GRANT EXECUTE ON FUNCTION app.delete_company(uuid) TO crm_app;
