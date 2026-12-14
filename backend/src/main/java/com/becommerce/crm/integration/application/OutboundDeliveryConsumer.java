package com.becommerce.crm.integration.application;

import com.becommerce.crm.integration.infrastructure.OutboundRabbitTopology;
import com.becommerce.crm.integration.infrastructure.PlatformRepository;
import com.becommerce.crm.integration.infrastructure.PlatformRepository.OutboundRow;
import com.becommerce.crm.integration.infrastructure.SafeHttpExecutor;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Entrega o aviso: POST JSON assinado. {@code X-Webhook-Signature: sha256=<hex>} é o
 * HMAC-SHA256 de {@code "<X-Webhook-Timestamp>.<corpo>"} com o segredo do aviso.
 * Resposta fora de 2xx ou erro de rede: lança, e o RabbitMQ tenta de novo.
 */
@Component
public class OutboundDeliveryConsumer {

    private static final Logger log = LoggerFactory.getLogger(OutboundDeliveryConsumer.class);

    private final PlatformRepository repository;
    private final OutboundWebhookService webhooks;
    private final SafeHttpExecutor http;
    private final ExecutionLogService logs;

    public OutboundDeliveryConsumer(PlatformRepository repository, OutboundWebhookService webhooks,
                                    SafeHttpExecutor http, ExecutionLogService logs) {
        this.repository = repository;
        this.webhooks = webhooks;
        this.http = http;
        this.logs = logs;
    }

    @RabbitListener(queues = OutboundRabbitTopology.QUEUE, containerFactory = "outboundWebhookContainerFactory")
    public void deliver(OutboundDelivery delivery) {
        OutboundRow row = IntegrationTenant.in(delivery.companyId(),
                () -> repository.findOutbound(delivery.companyId(), delivery.webhookId()).orElse(null));
        if (row == null || !row.active()) {
            return; // apagado ou pausado depois de enfileirar
        }
        String timestamp = String.valueOf(System.currentTimeMillis() / 1000);
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("User-Agent", "CRM-Webhooks/1.0");
        headers.put("X-Webhook-Id", delivery.deliveryId().toString());
        headers.put("X-Webhook-Event", delivery.eventType());
        headers.put("X-Webhook-Timestamp", timestamp);
        headers.put("X-Webhook-Signature", "sha256=" + sign(webhooks.secretOf(row), timestamp + "." + delivery.body()));
        String name = row.description() != null ? row.description() : row.url();
        try {
            SafeHttpExecutor.Result result = http.execute("POST", row.url(), headers, delivery.body());
            logs.record(delivery.companyId(), "OUTBOUND", row.id(), "Aviso: " + name, row.url(), result.status(),
                    result.success(), (int) result.durationMs(), result.success() ? null : "HTTP " + result.status(),
                    Map.of("event", delivery.eventType(), "deliveryId", delivery.deliveryId().toString()));
            if (!result.success()) {
                throw new IllegalStateException("Aviso respondeu HTTP " + result.status());
            }
        } catch (SafeHttpExecutor.BlockedTargetException e) {
            // Endereço proibido: tentar de novo não adianta.
            logs.record(delivery.companyId(), "OUTBOUND", row.id(), "Aviso: " + name, row.url(), null, false, 0,
                    e.getMessage(), Map.of("event", delivery.eventType()));
            log.warn("[AVISOS] webhookId={} destino bloqueado: {}", row.id(), e.getMessage());
        } catch (IllegalStateException e) {
            if (e.getMessage() == null || !e.getMessage().startsWith("Aviso respondeu")) {
                logs.record(delivery.companyId(), "OUTBOUND", row.id(), "Aviso: " + name, row.url(), null, false,
                        0, e.getMessage(), Map.of("event", delivery.eventType()));
            }
            throw e;
        }
    }

    static String sign(String secret, String content) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(content.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Assinatura indisponível", e);
        }
    }
}
