package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.port.output.LastInboundRepository;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.MessageWindow;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Regra única da janela de 24h, usada por todo envio de texto livre: atendente, assistente,
 * follow-up, campanha e mensagem programada. No QR Code não há janela.
 */
@Service
public class MessageWindowPolicy {

    public static final String CLOSED = "A janela de 24h está fechada. Neste canal, só é possível escrever "
            + "até 24 horas depois da última mensagem do cliente.";

    private final LastInboundRepository lastInbound;

    public MessageWindowPolicy(LastInboundRepository lastInbound) {
        this.lastInbound = lastInbound;
    }

    /** Motivo que impede o envio agora; vazio quando pode enviar. */
    public Optional<String> blocked(Channel channel, UUID conversationId) {
        return MessageWindow.appliesTo(channel.getProvider())
                ? check(lastInbound.findByConversation(channel.getCompanyId(), conversationId)) : Optional.empty();
    }

    /** Para envios feitos pelo número, sem conversa (campanha). */
    public Optional<String> blocked(Channel channel, String phone) {
        return MessageWindow.appliesTo(channel.getProvider())
                ? check(lastInbound.findByPhone(channel.getCompanyId(), channel.getId(), phone)) : Optional.empty();
    }

    public void requireOpen(Channel channel, UUID conversationId) {
        blocked(channel, conversationId).ifPresent(reason -> {
            throw new OmnichannelConflictException(reason);
        });
    }

    private static Optional<String> check(Optional<LocalDateTime> lastInboundAt) {
        return MessageWindow.since(lastInboundAt.orElse(null)).isOpen(LocalDateTime.now())
                ? Optional.empty() : Optional.of(CLOSED);
    }
}
