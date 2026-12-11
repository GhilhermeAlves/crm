package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.event.WhatsAppSendEvent;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppEventPublisher;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Coloca na fila de envio uma mensagem já gravada. */
final class SendQueue {

    private static final Logger log = LoggerFactory.getLogger(SendQueue.class);

    private SendQueue() {
    }

    /** Se a fila estiver fora do ar, a mensagem fica pendente e a recuperação a publica depois. */
    static void enqueue(WhatsAppEventPublisher publisher, Message m) {
        try {
            publisher.publishSend(WhatsAppSendEvent.of(m.getCompanyId(), m.getConversationId(), m.getId(),
                    m.getChannelId(), m.getRecipientPhone(), m.getBody()));
        } catch (RuntimeException e) {
            log.warn("Falha ao enfileirar envio (company={}, message={}): {}",
                    m.getCompanyId(), m.getId(), e.getMessage());
        }
    }
}
