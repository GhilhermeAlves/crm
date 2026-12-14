package com.becommerce.crm.integration.application;

import com.becommerce.crm.integration.infrastructure.OutboundRabbitTopology;
import com.becommerce.crm.integration.infrastructure.PlatformRepository.OutboundRow;
import com.becommerce.crm.shared.integration.IntegrationEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Depois do commit (nada sai se a operação foi desfeita), acha os avisos que assinam
 * o evento e põe uma entrega por aviso na fila. Falhar aqui nunca afeta quem gerou o evento.
 */
@Component
public class OutboundEventDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OutboundEventDispatcher.class);

    private final OutboundWebhookService webhooks;
    private final RabbitTemplate rabbit;
    private final ObjectMapper json;

    public OutboundEventDispatcher(OutboundWebhookService webhooks, RabbitTemplate rabbit, ObjectMapper json) {
        this.webhooks = webhooks;
        this.rabbit = rabbit;
        this.json = json;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(IntegrationEvent event) {
        try {
            for (OutboundRow row : webhooks.subscribers(event)) {
                rabbit.convertAndSend(OutboundRabbitTopology.EXCHANGE, OutboundRabbitTopology.ROUTING,
                        new OutboundDelivery(UUID.randomUUID(), event.companyId(), row.id(), event.type(),
                                body(event)));
            }
        } catch (RuntimeException e) {
            log.warn("[AVISOS] type={} companyId={} não enfileirado: {}", event.type(), event.companyId(),
                    e.getMessage());
        }
    }

    String body(IntegrationEvent event) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", event.id());
        body.put("event", event.type());
        body.put("occurredAt", event.occurredAt().toString());
        body.put("companyId", event.companyId());
        body.put("data", event.data());
        try {
            return json.writeValueAsString(body);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
