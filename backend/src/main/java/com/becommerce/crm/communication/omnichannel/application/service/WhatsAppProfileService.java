package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProfileRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Na primeira mensagem da conversa, busca na API do canal a foto do perfil e usa o nome do perfil
 * no lugar do nome provisório. Não usa IA. Falhar aqui não pode impedir o atendimento.
 */
@Service
public class WhatsAppProfileService {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppProfileService.class);
    private static final int MAX_NAME = 100;

    private final WhatsAppProfileRepository profiles;
    private final WhatsAppProvider provider;

    public WhatsAppProfileService(WhatsAppProfileRepository profiles, WhatsAppProvider provider) {
        this.profiles = profiles;
        this.provider = provider;
    }

    /** Chamar com o TenantContext da empresa já aberto. */
    public void firstMessage(UUID companyId, Conversation conversation, Channel channel, String senderName) {
        if (conversation.getContactId() != null && !conversation.isGroup()
                && profiles.isFirstInbound(companyId, conversation.getId())) {
            fill(companyId, conversation, channel, senderName);
        }
    }

    /**
     * Grava nome e foto do perfil, sem olhar se é a primeira mensagem (conversas antigas). Sem
     * {@code senderName}, pergunta o nome à API do canal.
     */
    public void fill(UUID companyId, Conversation conversation, Channel channel, String senderName) {
        UUID contactId = conversation.getContactId();
        if (contactId == null || conversation.isGroup() || channel.getType() != ChannelType.WHATSAPP) {
            return;
        }
        try {
            if ((senderName == null || senderName.isBlank()) && conversation.getExternalPhone() != null) {
                senderName = provider.profileName(channel.getExternalId(), conversation.getExternalPhone(),
                        channel.getCredentialRef()).orElse(null);
            }
            if (senderName != null && !senderName.isBlank()) {
                String[] parts = senderName.trim().split("\\s+", 2);
                profiles.setNameIfPlaceholder(companyId, contactId, cut(parts[0]),
                        parts.length > 1 ? cut(parts[1]) : null);
            }
            if (conversation.getExternalPhone() != null) {
                provider.profilePictureUrl(channel.getExternalId(), conversation.getExternalPhone(),
                        channel.getCredentialRef()).ifPresent(url -> profiles.setAvatarIfMissing(companyId, contactId, url));
            }
        } catch (RuntimeException e) {
            log.warn("[PERFIL] company={} conversation={} falhou: {}", companyId, conversation.getId(), e.getMessage());
        }
    }

    private static String cut(String s) {
        return s.length() <= MAX_NAME ? s : s.substring(0, MAX_NAME);
    }
}
