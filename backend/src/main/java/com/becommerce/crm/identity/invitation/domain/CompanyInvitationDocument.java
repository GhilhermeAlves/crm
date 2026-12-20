package com.becommerce.crm.identity.invitation.domain;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Documento adiantado pelo dono do CRM no convite de empresa (V218). O arquivo fica no armazenamento
 * da empresa que convidou; no aceite é copiado para a empresa criada.
 */
public record CompanyInvitationDocument(
        UUID id,
        UUID invitationId,
        UUID inviterCompanyId,
        UUID storageObjectId,
        String fileName,
        String contentType,
        long sizeBytes,
        LocalDateTime createdAt
) {
}
