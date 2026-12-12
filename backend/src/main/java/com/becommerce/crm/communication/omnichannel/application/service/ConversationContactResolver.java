package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.IgnoredContact;
import com.becommerce.crm.masterdata.contact.application.dto.request.CreateContactRequest;
import com.becommerce.crm.masterdata.contact.application.port.in.ContactUseCase;
import com.becommerce.crm.masterdata.contact.application.port.out.ContactRepository;
import com.becommerce.crm.masterdata.contact.domain.Contact;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Encontra ou cadastra a pessoa de uma conversa. Espera o {@code TenantContext} da empresa já definido. */
@Component
public class ConversationContactResolver {

    private static final int MAX_NAME = 100;
    private static final int MAX_PHONE = 20;

    private final ContactRepository contactRepository;
    private final ContactUseCase contactUseCase;

    public ConversationContactResolver(ContactRepository contactRepository, ContactUseCase contactUseCase) {
        this.contactRepository = contactRepository;
        this.contactUseCase = contactUseCase;
    }

    /** Contato já ligado à conversa ou, no WhatsApp, cadastrado com o mesmo telefone. */
    public UUID find(UUID companyId, Conversation conversation, ChannelType channelType) {
        if (conversation.getContactId() != null) {
            return conversation.getContactId();
        }
        return channelType == ChannelType.WHATSAPP ? findByPhone(companyId, conversation.getExternalPhone()) : null;
    }

    public UUID create(UUID companyId, String name, String phone, ChannelType channelType) {
        String[] parts = name.trim().split("\\s+", 2);
        String notes = channelType == ChannelType.INSTAGRAM ? "Contato vindo do Instagram Direct." : null;
        return contactUseCase.create(companyId, new CreateContactRequest(
                truncate(parts[0], MAX_NAME), parts.length > 1 ? truncate(parts[1], MAX_NAME) : null, null,
                null, phone == null ? null : truncate(phone, MAX_PHONE), notes, null, null,
                null, null, null, null, null,
                null, null, null, null, null, null, null,
                null, null, null, null, null,
                null, null, null), null).id();
    }

    /** Contato com o mesmo telefone (aceita variações com/sem 9 e +55). */
    public UUID findByPhone(UUID companyId, String phone) {
        if (phone == null) {
            return null;
        }
        for (String variant : IgnoredContact.phoneVariants(phone)) {
            for (String candidate : List.of(variant, "+" + variant)) {
                Optional<Contact> contact = contactRepository.findByCompanyIdAndPhone(companyId, candidate);
                if (contact.isPresent()) {
                    return contact.get().getId();
                }
            }
        }
        return null;
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
