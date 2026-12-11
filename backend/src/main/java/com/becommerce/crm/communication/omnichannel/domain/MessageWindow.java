package com.becommerce.crm.communication.omnichannel.domain;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Janela de 24h da Meta: depois da última mensagem do cliente, a empresa tem 24 horas
 * para escrever livremente. Só existe nos canais oficiais; {@code expiresAt} nulo = o
 * cliente ainda não escreveu.
 */
public record MessageWindow(LocalDateTime expiresAt) {

    public static final Duration LENGTH = Duration.ofHours(24);
    /** A partir daqui a tela avisa que está acabando. */
    public static final Duration CLOSING = Duration.ofHours(2);

    public static boolean appliesTo(ChannelProvider provider) {
        return provider == ChannelProvider.META_CLOUD || provider == ChannelProvider.META_INSTAGRAM;
    }

    public static MessageWindow since(LocalDateTime lastInboundAt) {
        return new MessageWindow(lastInboundAt == null ? null : lastInboundAt.plus(LENGTH));
    }

    public boolean isOpen(LocalDateTime now) {
        return expiresAt != null && now.isBefore(expiresAt);
    }
}
