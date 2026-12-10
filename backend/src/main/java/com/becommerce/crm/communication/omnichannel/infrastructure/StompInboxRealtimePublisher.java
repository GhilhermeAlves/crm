package com.becommerce.crm.communication.omnichannel.infrastructure;

import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher;
import com.becommerce.crm.shared.websocket.security.RealtimeTopics;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

/** Publica no tópico da empresa. O aviso leva só ids: a tela busca os dados pela API. */
@Component
public class StompInboxRealtimePublisher implements InboxRealtimePublisher {

    private static final Logger log = LoggerFactory.getLogger(StompInboxRealtimePublisher.class);

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Payload(String type, UUID conversationId) {
    }

    private final SimpMessagingTemplate messaging;

    public StompInboxRealtimePublisher(@Lazy SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    @Override
    public void publish(UUID companyId, UUID conversationId, Change change) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            send(companyId, conversationId, change);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                send(companyId, conversationId, change);
            }
        });
    }

    private void send(UUID companyId, UUID conversationId, Change change) {
        try {
            messaging.convertAndSend(RealtimeTopics.inbox(companyId), new Payload(change.code(), conversationId));
        } catch (RuntimeException e) {
            log.warn("Falha ao avisar as telas (company={}, tipo={}): {}", companyId, change.code(), e.getMessage());
        }
    }
}
