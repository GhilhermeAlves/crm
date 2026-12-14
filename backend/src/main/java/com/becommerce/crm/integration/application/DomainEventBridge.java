package com.becommerce.crm.integration.application;

import com.becommerce.crm.communication.omnichannel.domain.ConversationResolvedEvent;
import com.becommerce.crm.finance.transaction.application.service.FinancialTransactionChangedEvent;
import com.becommerce.crm.shared.integration.IntegrationEvent;
import com.becommerce.crm.shared.integration.IntegrationEvents;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Eventos de domínio que já existiam, repassados como avisos de saída. */
@Component
public class DomainEventBridge {

    @EventListener
    public void on(ConversationResolvedEvent event) {
        var data = IntegrationEvents.data("conversationId", event.conversationId(), "userId", event.actorUserId());
        IntegrationEvents.emit(event.companyId(), "conversation.resolved", data, IntegrationEvent.Scope.NONE);
        IntegrationEvents.emit(event.companyId(), "ticket.closed", data, IntegrationEvent.Scope.NONE);
    }

    @EventListener
    public void on(FinancialTransactionChangedEvent event) {
        IntegrationEvents.emit(event.companyId(), "billing.transaction_changed", IntegrationEvents.data(
                "transactionId", event.transactionId(), "kind", String.valueOf(event.kind())),
                IntegrationEvent.Scope.NONE);
    }
}
