package com.becommerce.crm.masterdata.contact.profile.application.port.out;

import com.becommerce.crm.masterdata.contact.profile.application.dto.ConsentEventResponse;
import com.becommerce.crm.masterdata.contact.profile.application.dto.ContactProfileRequest;
import com.becommerce.crm.masterdata.contact.profile.application.dto.ContactTagResponse;
import com.becommerce.crm.masterdata.contact.profile.domain.MessagingConsent;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Ficha de relacionamento e etiquetas do cliente. */
public interface ContactProfileRepository {

    /** O que foi gravado, com os nomes do setor e do responsável. */
    record Profile(MessagingConsent consent, UUID queueId, String queueName, UUID assigneeId,
                   String assigneeName, String preferredPhone, String companyName, String jobTitle) {
        public static final Profile EMPTY = new Profile(MessagingConsent.UNKNOWN, null, null, null, null, null);

        /** Sem empresa nem cargo. */
        public Profile(MessagingConsent consent, UUID queueId, String queueName, UUID assigneeId,
                       String assigneeName, String preferredPhone) {
            this(consent, queueId, queueName, assigneeId, assigneeName, preferredPhone, null, null);
        }
    }

    record Stats(UUID conversationId, long tickets, long closedTickets, BigDecimal wonValue) {
    }

    Optional<Profile> find(UUID companyId, UUID contactId);

    void save(UUID companyId, UUID contactId, ContactProfileRequest profile);

    void appendConsent(UUID companyId, UUID contactId, MessagingConsent consent, UUID actorId, String actorName);

    List<ConsentEventResponse> consentHistory(UUID companyId, UUID contactId, int limit);

    /** Números do cadastro e das conversas, sem repetir. */
    List<String> phones(UUID companyId, UUID contactId);

    Stats stats(UUID companyId, UUID contactId);

    boolean queueExists(UUID companyId, UUID queueId);

    boolean isActiveMember(UUID companyId, UUID userId);

    /** O cliente (pelo cadastro ou pelo número) recusou receber mensagens? */
    boolean denies(UUID companyId, UUID contactId, String phone);

    /** Etiquetas em uso na empresa, por nome. */
    List<ContactTagResponse> tagsInUse(UUID companyId);

    List<ContactTagResponse> tags(UUID companyId, UUID contactId);

    /** Deixa o cliente só com estas etiquetas; cria as que faltam. */
    void replaceTags(UUID companyId, UUID contactId, List<String> names);
}
