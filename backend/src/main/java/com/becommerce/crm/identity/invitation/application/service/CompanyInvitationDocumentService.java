package com.becommerce.crm.identity.invitation.application.service;

import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.DocumentView;
import com.becommerce.crm.identity.invitation.application.port.output.CompanyInvitationDocumentRepository;
import com.becommerce.crm.identity.invitation.application.port.output.CompanyInvitationRepository;
import com.becommerce.crm.identity.invitation.domain.CompanyInvitation;
import com.becommerce.crm.identity.invitation.domain.CompanyInvitationDocument;
import com.becommerce.crm.identity.invitation.domain.exception.InvitationNotFoundException;
import com.becommerce.crm.identity.invitation.domain.exception.InvitationRuleViolationException;
import com.becommerce.crm.masterdata.storage.application.dto.StorageDownload;
import com.becommerce.crm.masterdata.storage.application.dto.StorageResponse;
import com.becommerce.crm.masterdata.storage.application.port.input.StorageUseCase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Documentos que o dono do CRM adianta no convite de empresa (V218). O arquivo é gravado como
 * temporário no armazenamento da empresa que convidou (não consome a cota dela nem aparece na
 * lista de arquivos); no aceite é copiado para a empresa criada.
 */
@Service
public class CompanyInvitationDocumentService {

    private static final Logger log = LoggerFactory.getLogger(CompanyInvitationDocumentService.class);

    static final long MAX_BYTES = 10L * 1024 * 1024;
    static final int MAX_DOCUMENTS = 10;

    private final CompanyInvitationRepository invitations;
    private final CompanyInvitationDocumentRepository documents;
    private final StorageUseCase storage;

    public CompanyInvitationDocumentService(CompanyInvitationRepository invitations,
                                            CompanyInvitationDocumentRepository documents,
                                            StorageUseCase storage) {
        this.invitations = invitations;
        this.documents = documents;
        this.storage = storage;
    }

    @Transactional
    public DocumentView upload(UUID inviterCompanyId, UUID invitationId, String fileName, byte[] data,
                               UUID userId) {
        TenantContext.setCompanyId(inviterCompanyId);
        CompanyInvitation invitation = findOwn(inviterCompanyId, invitationId);
        if (!invitation.isPending() || invitation.isExpired()) {
            throw new InvitationRuleViolationException("Só é possível anexar documentos a convites pendentes.");
        }
        if (documents.findByInvitationId(invitationId).size() >= MAX_DOCUMENTS) {
            throw new InvitationRuleViolationException("Limite de " + MAX_DOCUMENTS + " documentos por convite.");
        }
        if (data == null || data.length == 0) {
            throw new InvitationRuleViolationException("Arquivo vazio.");
        }
        if (data.length > MAX_BYTES) {
            throw new InvitationRuleViolationException("Arquivo maior que 10 MB.");
        }
        String contentType = detectType(data);
        String name = safeName(fileName);

        StorageResponse stored = storage.uploadTemporary(inviterCompanyId, name, contentType, data, userId);
        TenantContext.setCompanyId(inviterCompanyId); // o armazenamento limpa o contexto ao terminar
        CompanyInvitationDocument document = documents.save(new CompanyInvitationDocument(UUID.randomUUID(),
                invitationId, inviterCompanyId, stored.id(), name, contentType, data.length, LocalDateTime.now()));
        return view(document);
    }

    @Transactional(readOnly = true)
    public List<DocumentView> list(UUID inviterCompanyId, UUID invitationId) {
        TenantContext.setCompanyId(inviterCompanyId);
        findOwn(inviterCompanyId, invitationId);
        return documents.findByInvitationId(invitationId).stream().map(CompanyInvitationDocumentService::view)
                .toList();
    }

    @Transactional
    public void delete(UUID inviterCompanyId, UUID invitationId, UUID documentId) {
        TenantContext.setCompanyId(inviterCompanyId);
        findOwn(inviterCompanyId, invitationId);
        CompanyInvitationDocument document = documents.findById(documentId)
                .filter(d -> d.invitationId().equals(invitationId))
                .orElseThrow(() -> new InvitationNotFoundException("Documento não encontrado."));
        documents.deleteById(documentId);
        storage.delete(inviterCompanyId, document.storageObjectId());
        TenantContext.setCompanyId(inviterCompanyId);
    }

    /** Documentos visíveis sob o contexto atual (empresa que convidou ou token do convite). */
    public List<DocumentView> visible(UUID invitationId) {
        return documents.findByInvitationId(invitationId).stream().map(CompanyInvitationDocumentService::view)
                .toList();
    }

    /** Conteúdo de um documento já autorizado pelo chamador (token do convite conferido). */
    public StorageDownload read(CompanyInvitation invitation, UUID documentId) {
        CompanyInvitationDocument document = documents.findById(documentId)
                .filter(d -> d.invitationId().equals(invitation.getId()))
                .orElseThrow(() -> new InvitationNotFoundException("Documento não encontrado."));
        return storage.download(invitation.getInviterCompanyId(), document.storageObjectId());
    }

    /**
     * Copia os documentos do convite para a empresa criada. Uma falha (cota, arquivo removido) não
     * impede a criação da empresa: o documento fica só no convite e o erro vai para o log.
     * Atenção: o armazenamento limpa o {@link TenantContext}; quem chama restaura o seu.
     */
    public int copyToCompany(UUID invitationId, CompanyInvitation invitation, UUID companyId, UUID userId) {
        int copied = 0;
        for (CompanyInvitationDocument document : documents.findByInvitationId(invitationId)) {
            try {
                StorageDownload file = storage.download(invitation.getInviterCompanyId(), document.storageObjectId());
                storage.upload(companyId, file.fileName(), file.contentType(), file.data(), userId);
                copied++;
            } catch (RuntimeException e) {
                log.warn("Documento {} do convite {} não foi copiado para a empresa {}: {}",
                        document.id(), invitationId, companyId, e.getMessage());
            }
        }
        return copied;
    }

    private CompanyInvitation findOwn(UUID inviterCompanyId, UUID invitationId) {
        return invitations.findById(invitationId)
                .filter(i -> i.getInviterCompanyId().equals(inviterCompanyId))
                .orElseThrow(() -> new InvitationNotFoundException("Convite não encontrado: " + invitationId));
    }

    /** Tipo pelo conteúdo, não pelo nome: só PDF, JPEG e PNG. */
    static String detectType(byte[] data) {
        if (startsWith(data, 0x25, 0x50, 0x44, 0x46)) {
            return "application/pdf";
        }
        if (startsWith(data, 0xFF, 0xD8, 0xFF)) {
            return "image/jpeg";
        }
        if (startsWith(data, 0x89, 0x50, 0x4E, 0x47)) {
            return "image/png";
        }
        throw new InvitationRuleViolationException("Envie PDF, JPG ou PNG.");
    }

    private static boolean startsWith(byte[] data, int... signature) {
        if (data.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if ((data[i] & 0xFF) != signature[i]) {
                return false;
            }
        }
        return true;
    }

    static String safeName(String fileName) {
        String name = fileName == null ? "" : fileName.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).strip();
        if (name.isEmpty()) {
            return "documento";
        }
        return name.length() > 200 ? name.substring(name.length() - 200) : name;
    }

    private static DocumentView view(CompanyInvitationDocument d) {
        return new DocumentView(d.id(), d.fileName(), d.contentType(), d.sizeBytes(), d.createdAt());
    }
}
