package com.becommerce.crm.communication.omnichannel.infrastructure;

import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher.Change;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class StompInboxRealtimePublisherTest {

    private final SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);
    private final StompInboxRealtimePublisher publisher = new StompInboxRealtimePublisher(messaging);
    private final UUID company = UUID.randomUUID();
    private final UUID conversation = UUID.randomUUID();

    @AfterEach
    void clear() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void dentroDaTransacao_soAvisaDepoisDoCommit() {
        TransactionSynchronizationManager.initSynchronization();
        publisher.publish(company, conversation, Change.MESSAGE_NEW);
        verifyNoInteractions(messaging);

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(messaging).convertAndSend("/topic/companies/" + company + "/inbox",
                new StompInboxRealtimePublisher.Payload("message.new", conversation));
    }

    @Test
    void falhaNoAviso_naoDerrubaAOperacao() {
        doThrow(new MessageDeliveryException("fora do ar")).when(messaging).convertAndSend(anyString(), any(Object.class));
        assertDoesNotThrow(() -> publisher.publish(company, conversation, Change.CONVERSATION_UPDATED));
    }
}
