package com.becommerce.crm.masterdata.contact.profile.application.service;

import com.becommerce.crm.masterdata.contact.profile.application.port.out.ContactProfileRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

/**
 * Quem recusou mensagens não recebe campanha nem follow-up. A resposta de um atendente a quem
 * escreveu continua liberada. Roda no contexto de empresa de quem chama.
 */
@Service
public class MessagingConsentPolicy {

    public static final String DENIED = "O cliente não autorizou receber mensagens.";

    private final ContactProfileRepository profiles;

    public MessagingConsentPolicy(ContactProfileRepository profiles) {
        this.profiles = profiles;
    }

    /** Motivo que impede o envio; vazio quando pode enviar. {@code contactId} é opcional. */
    public Optional<String> blocked(UUID companyId, UUID contactId, String phone) {
        return profiles.denies(companyId, contactId, phone) ? Optional.of(DENIED) : Optional.empty();
    }
}
