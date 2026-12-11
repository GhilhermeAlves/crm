package com.becommerce.crm.masterdata.contact.profile.application.service;

import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.masterdata.contact.application.port.out.ContactRepository;
import com.becommerce.crm.masterdata.contact.domain.Contact;
import com.becommerce.crm.masterdata.contact.domain.exception.ContactNotFoundException;
import com.becommerce.crm.masterdata.contact.domain.exception.ContactValidationException;
import com.becommerce.crm.masterdata.contact.profile.application.dto.ContactProfileRequest;
import com.becommerce.crm.masterdata.contact.profile.application.port.out.ContactProfileRepository;
import com.becommerce.crm.masterdata.contact.profile.application.port.out.ContactProfileRepository.Profile;
import com.becommerce.crm.masterdata.contact.profile.domain.MessagingConsent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ContactProfileServiceTest {

    private final ContactProfileRepository profiles = mock(ContactProfileRepository.class);
    private final ContactRepository contacts = mock(ContactRepository.class);
    private final ContactProfileService service =
            new ContactProfileService(profiles, contacts, mock(TenantAuditRecorder.class));

    private final UUID company = UUID.randomUUID();
    private final UUID ana = UUID.randomUUID();
    private UUID contact;

    @BeforeEach
    void data() {
        Contact maria = Contact.create(company, "Maria", "Souza", null, "11999998888", null, null, null,
                null, null, null, null, null, null);
        contact = maria.getId();
        when(contacts.findById(contact)).thenReturn(Optional.of(maria));
        when(profiles.phones(company, contact)).thenReturn(List.of("11999998888"));
        when(profiles.stats(company, contact)).thenReturn(
                new ContactProfileRepository.Stats(null, 0, 0, BigDecimal.ZERO));
    }

    private void stored(MessagingConsent consent, UUID assignee) {
        when(profiles.find(company, contact)).thenReturn(Optional.of(
                new Profile(consent, null, null, assignee, "Ana", null)));
    }

    @Test
    void mudarAutorizacao_registraQuemFoi() {
        var request = new ContactProfileRequest(MessagingConsent.DENIED, null, null, null);
        service.update(company, contact, request, ana, "Ana");
        verify(profiles).save(company, contact, request);
        verify(profiles).appendConsent(company, contact, MessagingConsent.DENIED, ana, "Ana");
    }

    @Test
    void mesmaAutorizacao_naoGeraRegistro() {
        stored(MessagingConsent.GRANTED, null);
        service.update(company, contact, new ContactProfileRequest(MessagingConsent.GRANTED, null, null,
                "11999998888"), ana, "Ana");
        verify(profiles, never()).appendConsent(any(), any(), any(), any(), any());
    }

    @Test
    void recusaSetorResponsavelENumeroDeFora() {
        for (var request : List.of(
                new ContactProfileRequest(MessagingConsent.UNKNOWN, UUID.randomUUID(), null, null),
                new ContactProfileRequest(MessagingConsent.UNKNOWN, null, UUID.randomUUID(), null),
                new ContactProfileRequest(MessagingConsent.UNKNOWN, null, null, "21000000000"))) {
            assertThrows(ContactValidationException.class,
                    () -> service.update(company, contact, request, ana, "Ana"));
        }
        verify(profiles, never()).save(any(), any(), any());
    }

    @Test
    void responsavelQueJaEraDaCarteiraESaiu_naoImpedeSalvar() {
        UUID former = UUID.randomUUID();
        stored(MessagingConsent.UNKNOWN, former);
        var request = new ContactProfileRequest(MessagingConsent.GRANTED, null, former, null);
        service.update(company, contact, request, ana, "Ana");
        verify(profiles).save(company, contact, request);
    }

    @Test
    void etiquetasIguais_viramUmaSo() {
        service.setTags(company, contact, List.of(" VIP ", "vip", "Retorno"));
        verify(profiles).replaceTags(company, contact, List.of("Retorno", "VIP"));
    }

    @Test
    void clienteDeOutraEmpresa_naoExiste() {
        assertThrows(ContactNotFoundException.class, () -> service.get(UUID.randomUUID(), contact));
    }
}
