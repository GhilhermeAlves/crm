package com.becommerce.crm.identity.invitation.application.port.output;

import com.becommerce.crm.identity.invitation.domain.CompanyInvitationDocument;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Documentos do convite de empresa (V218), sob RLS: empresa que convidou ou token do convite. */
public interface CompanyInvitationDocumentRepository {

    CompanyInvitationDocument save(CompanyInvitationDocument document);

    List<CompanyInvitationDocument> findByInvitationId(UUID invitationId);

    Optional<CompanyInvitationDocument> findById(UUID documentId);

    void deleteById(UUID documentId);
}
