-- =============================================================================
-- V218 — Convite de empresa em etapas (2026-12-19).
--   * company_invitations.inviter_email: e-mail de quem enviou (suporte do convidado).
--   * company_invitations.password_updated_at: conta já existente definiu senha nova no aceite.
--   * company_invitation_documents: documentos adiantados pelo dono do CRM no convite.
--   * user_onboarding_tours: tour de boas-vindas concluído/pulado, por usuário.
--   Os valores da vitrine não têm tabela: vêm do Catálogo de quem convida (produtos com código
--   MODULO-<MÓDULO> e PLANO-<PLANO>), que os agentes de IA também consultam.
-- =============================================================================

ALTER TABLE company_invitations ADD COLUMN inviter_email varchar(255);
ALTER TABLE company_invitations ADD COLUMN password_updated_at timestamp;

UPDATE company_invitations ci
   SET inviter_email = u.email
  FROM users u
 WHERE u.id = ci.invited_by AND ci.inviter_email IS NULL;

-- Documentos do convite. Os arquivos ficam no armazenamento da empresa que convidou; no aceite
-- são copiados para a empresa criada. O convidado só os lê pelo token do convite.
CREATE TABLE company_invitation_documents (
    id                 uuid         NOT NULL DEFAULT gen_random_uuid(),
    invitation_id      uuid         NOT NULL,
    inviter_company_id uuid         NOT NULL,
    storage_object_id  uuid         NOT NULL,
    file_name          varchar(255) NOT NULL,
    content_type       varchar(120) NOT NULL,
    size_bytes         bigint       NOT NULL,
    created_at         timestamp    NOT NULL DEFAULT now(),
    CONSTRAINT company_invitation_documents_pkey PRIMARY KEY (id),
    CONSTRAINT fk_company_invitation_documents_invitation FOREIGN KEY (invitation_id)
        REFERENCES company_invitations(id) ON DELETE CASCADE,
    CONSTRAINT fk_company_invitation_documents_inviter FOREIGN KEY (inviter_company_id)
        REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_company_invitation_documents_object FOREIGN KEY (storage_object_id)
        REFERENCES storage_objects(id) ON DELETE CASCADE
);

CREATE INDEX idx_company_invitation_documents_invitation ON company_invitation_documents(invitation_id);

ALTER TABLE company_invitation_documents ENABLE ROW LEVEL SECURITY;
ALTER TABLE company_invitation_documents FORCE ROW LEVEL SECURITY;

CREATE POLICY company_invitation_documents_admin_policy ON company_invitation_documents
    FOR ALL USING (inviter_company_id = app.current_tenant_id())
    WITH CHECK (inviter_company_id = app.current_tenant_id());

CREATE POLICY company_invitation_documents_token_select_policy ON company_invitation_documents
    FOR SELECT USING (EXISTS (
        SELECT 1 FROM company_invitations ci
         WHERE ci.id = company_invitation_documents.invitation_id
           AND ci.token_hash = app.current_invitation_token_hash()));

GRANT SELECT, INSERT, UPDATE, DELETE ON company_invitation_documents TO crm_app;

-- Tour por usuário. Quem já usa o CRM entra como concluído: o tour é para os novos acessos.
CREATE TABLE user_onboarding_tours (
    user_id      uuid      NOT NULL,
    completed_at timestamp NOT NULL DEFAULT now(),
    skipped      boolean   NOT NULL DEFAULT false,
    CONSTRAINT user_onboarding_tours_pkey PRIMARY KEY (user_id),
    CONSTRAINT fk_user_onboarding_tours_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

GRANT SELECT, INSERT, UPDATE ON user_onboarding_tours TO crm_app;

INSERT INTO user_onboarding_tours (user_id, skipped)
SELECT id, true FROM users
ON CONFLICT (user_id) DO NOTHING;
