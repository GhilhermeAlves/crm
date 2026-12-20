package com.becommerce.crm.identity.invitation.application.service;

import com.becommerce.crm.identity.invitation.application.port.output.CompanyInvitationDocumentRepository;
import com.becommerce.crm.identity.invitation.application.port.output.CompanyInvitationRepository;
import com.becommerce.crm.identity.invitation.domain.CompanyInvitation;
import com.becommerce.crm.identity.invitation.domain.exception.InvitationRuleViolationException;
import com.becommerce.crm.masterdata.storage.application.port.input.StorageUseCase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CompanyInvitationDocumentServiceTest {

    private final CompanyInvitationRepository invitations = mock(CompanyInvitationRepository.class);
    private final CompanyInvitationDocumentRepository documents = mock(CompanyInvitationDocumentRepository.class);
    private final StorageUseCase storage = mock(StorageUseCase.class);
    private final CompanyInvitationDocumentService service =
            new CompanyInvitationDocumentService(invitations, documents, storage);
    private final UUID inviter = UUID.randomUUID();

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    @Test
    void acceptsOnlyPdfJpegAndPngByContent() {
        assertEquals("application/pdf", CompanyInvitationDocumentService.detectType("%PDF-1.7".getBytes()));
        assertEquals("image/jpeg", CompanyInvitationDocumentService.detectType(
                new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00}));
        assertEquals("image/png", CompanyInvitationDocumentService.detectType(
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D}));
        assertThrows(InvitationRuleViolationException.class,
                () -> CompanyInvitationDocumentService.detectType("<html>".getBytes()));
    }

    @Test
    void keepsOnlyTheFileNameWithoutFolders() {
        assertEquals("cartao.pdf", CompanyInvitationDocumentService.safeName("C:\\\\docs\\\\cartao.pdf"));
        assertEquals("cartao.pdf", CompanyInvitationDocumentService.safeName("../../cartao.pdf"));
        assertEquals("documento", CompanyInvitationDocumentService.safeName("  "));
    }

    @Test
    void refusesDocumentsOnInvitationThatIsNotPending() {
        CompanyInvitation invitation = CompanyInvitation.create(inviter, "dono@clinica.com", "Dono", "DENTAL",
                "CRM", "STARTER", 3, null, "hash", UUID.randomUUID());
        invitation.revoke();
        when(invitations.findById(invitation.getId())).thenReturn(Optional.of(invitation));

        assertThrows(InvitationRuleViolationException.class, () -> service.upload(inviter, invitation.getId(),
                "cartao.pdf", "%PDF-1.7".getBytes(), UUID.randomUUID()));
        verify(storage, never()).uploadTemporary(any(), anyString(), anyString(), any(), any());
    }

    @Test
    void refusesInvitationOfAnotherCompany() {
        CompanyInvitation invitation = CompanyInvitation.create(UUID.randomUUID(), "dono@clinica.com", "Dono",
                "DENTAL", "CRM", "STARTER", 3, null, "hash", UUID.randomUUID());
        when(invitations.findById(invitation.getId())).thenReturn(Optional.of(invitation));

        assertThrows(RuntimeException.class, () -> service.upload(inviter, invitation.getId(),
                "cartao.pdf", "%PDF-1.7".getBytes(), UUID.randomUUID()));
        verify(storage, never()).uploadTemporary(any(), anyString(), anyString(), any(), any());
    }
}
