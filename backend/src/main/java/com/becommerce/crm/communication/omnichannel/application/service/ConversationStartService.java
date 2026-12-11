package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.masterdata.contact.application.port.out.ContactRepository;
import com.becommerce.crm.masterdata.contact.domain.Contact;
import com.becommerce.crm.masterdata.contact.profile.application.port.out.ContactProfileRepository;
import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.StartConversationRequest;
import com.becommerce.crm.communication.omnichannel.application.port.input.OmnichannelInboxUseCase;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelIgnoredContactRepository;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelStatus;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.IgnoredContact;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

/** A equipe escreve primeiro. Tudo é conferido antes de abrir, para não sobrar conversa vazia. */
@Service
public class ConversationStartService {

    private final OmnichannelChannelRepository channels;
    private final ContactRepository contacts;
    private final ContactProfileRepository profiles;
    private final OmnichannelIgnoredContactRepository ignored;
    private final MessageWindowPolicy windowPolicy;
    private final ChannelTemplateService templates;
    private final ConversationOpener opener;
    private final OmnichannelInboxUseCase inbox;

    public ConversationStartService(OmnichannelChannelRepository channels, ContactRepository contacts,
                                    ContactProfileRepository profiles, OmnichannelIgnoredContactRepository ignored,
                                    MessageWindowPolicy windowPolicy, ChannelTemplateService templates,
                                    ConversationOpener opener, OmnichannelInboxUseCase inbox) {
        this.channels = channels;
        this.contacts = contacts;
        this.profiles = profiles;
        this.ignored = ignored;
        this.windowPolicy = windowPolicy;
        this.templates = templates;
        this.opener = opener;
        this.inbox = inbox;
    }

    private record Target(Channel channel, UUID contactId, String phone) {
    }

    public UUID start(UUID companyId, StartConversationRequest request, Actor actor) {
        boolean template = request.templateId() != null;
        String body = request.body() == null ? "" : request.body().trim();
        if (!template && body.isEmpty()) {
            throw new OmnichannelValidationException("Escreva a primeira mensagem.");
        }
        Target target = resolve(companyId, request, template);
        if (template) {
            templates.fill(companyId, target.channel().getId(), request.templateId(), request.values());
        }
        UUID conversationId = opener.open(target.channel(), target.contactId(), target.phone(), actor);
        if (template) {
            templates.send(companyId, conversationId, request.templateId(), request.values(), actor);
        } else {
            inbox.send(companyId, conversationId, body, actor.name());
        }
        return conversationId;
    }

    private Target resolve(UUID companyId, StartConversationRequest request, boolean template) {
        try {
            TenantContext.setCompanyId(companyId);
            Channel channel = channels.findById(request.channelId()).filter(c -> c.getCompanyId().equals(companyId))
                    .orElseThrow(() -> new OmnichannelNotFoundException(request.channelId(), "Canal"));
            if (channel.getType() != ChannelType.WHATSAPP || channel.getStatus() != ChannelStatus.ACTIVE) {
                throw new OmnichannelValidationException("Escolha um canal de WhatsApp ativo.");
            }
            Contact contact = request.contactId() == null ? null : contacts.findById(request.contactId())
                    .filter(c -> c.getCompanyId().equals(companyId))
                    .orElseThrow(() -> new OmnichannelNotFoundException(request.contactId(), "Cliente"));
            String phone = IgnoredContact.normalizePhone(phone(companyId, request.phone(), contact));
            if (!phone.matches("[1-9]\\d{9,14}")) {
                throw new OmnichannelValidationException("Informe um número válido, com DDD.");
            }
            if (IgnoredContact.phoneVariants(phone).stream()
                    .anyMatch(p -> ignored.existsByCompanyAndPhone(companyId, p))) {
                throw new OmnichannelConflictException("Este número está na lista de contatos ignorados.");
            }
            if (!template) {
                windowPolicy.blocked(channel, phone).ifPresent(reason -> {
                    throw new OmnichannelConflictException(reason);
                });
            }
            UUID contactId = contact != null ? contact.getId() : IgnoredContact.phoneVariants(phone).stream()
                    .map(p -> contacts.findByCompanyIdAndPhone(companyId, p)).flatMap(Optional::stream)
                    .map(Contact::getId).findFirst().orElse(null);
            return new Target(channel, contactId, phone);
        } finally {
            TenantContext.clear();
        }
    }

    /** Número digitado; senão, o preferido da ficha; senão, o do cadastro. */
    private String phone(UUID companyId, String typed, Contact contact) {
        if (typed != null && !typed.isBlank()) {
            return typed;
        }
        if (contact == null) {
            throw new OmnichannelValidationException("Escolha um cliente ou informe o número.");
        }
        return profiles.find(companyId, contact.getId()).map(ContactProfileRepository.Profile::preferredPhone)
                .filter(p -> !p.isBlank())
                .orElse(contact.getMobile() != null && !contact.getMobile().isBlank() ? contact.getMobile()
                        : contact.getPhone());
    }
}
