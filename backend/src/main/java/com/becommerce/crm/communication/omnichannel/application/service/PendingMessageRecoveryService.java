package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.event.WhatsAppSendEvent;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppEventPublisher;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageStatus;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Cuida das mensagens que ficaram em PENDING: evento perdido (RabbitMQ fora do ar)
 * volta para a fila; envio interrompido no meio ou antigo demais vira falha, porque
 * reenviar sozinho poderia duplicar a mensagem para o cliente.
 */
@Service
public class PendingMessageRecoveryService {

    private static final Logger log = LoggerFactory.getLogger(PendingMessageRecoveryService.class);

    /** Sem reserva há mais que isto: o evento provavelmente se perdeu. */
    public static final Duration UNCLAIMED_AFTER = Duration.ofMinutes(2);
    /** Reservada há mais que isto: o envio foi interrompido (bem acima do timeout do provedor). */
    public static final Duration CLAIMED_AFTER = Duration.ofMinutes(5);

    static final String UNCONFIRMED = "Envio não confirmado. Confira no WhatsApp antes de tentar de novo.";
    static final String EXPIRED = "A mensagem não saiu a tempo.";

    private final OmnichannelMessageRepository messageRepository;
    private final OmnichannelMessagePersister messagePersister;
    private final WhatsAppEventPublisher eventPublisher;

    public PendingMessageRecoveryService(OmnichannelMessageRepository messageRepository,
                                         OmnichannelMessagePersister messagePersister,
                                         WhatsAppEventPublisher eventPublisher) {
        this.messageRepository = messageRepository;
        this.messagePersister = messagePersister;
        this.eventPublisher = eventPublisher;
    }

    public void recover(UUID companyId, UUID messageId, LocalDateTime updatedAt, LocalDateTime claimedAt) {
        TenantContext.setCompanyId(companyId);
        try {
            LocalDateTime now = LocalDateTime.now();
            boolean claimed = claimedAt != null;
            if (claimed || updatedAt.isBefore(now.minus(OmnichannelMessagePersister.AUTO_SEND_WINDOW))) {
                if (messagePersister.expirePending(companyId, messageId, now.minus(CLAIMED_AFTER),
                        claimed ? UNCONFIRMED : EXPIRED)) {
                    log.warn("[WHATSAPP][RECOVERY] companyId={} messageId={} marcada como falha (reservada={})",
                            companyId, messageId, claimed);
                }
                return;
            }
            Message message = messageRepository.findById(messageId).orElse(null);
            if (message == null || !message.getCompanyId().equals(companyId)
                    || message.getStatus() != MessageStatus.PENDING) {
                return;
            }
            eventPublisher.publishSend(WhatsAppSendEvent.of(companyId, message.getConversationId(), messageId,
                    message.getChannelId(), message.getRecipientPhone(), message.getBody()));
            log.info("[WHATSAPP][RECOVERY] companyId={} messageId={} devolvida à fila", companyId, messageId);
        } finally {
            TenantContext.clear();
        }
    }
}
