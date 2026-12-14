package com.becommerce.crm.integration.web;

import com.becommerce.crm.integration.application.InboundWebhookService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Link público de "Receber dados" (sem sessão). Aceita JSON de até 256 KB.
 * Respostas curtas e iguais para link inexistente: nada sobre a empresa vaza.
 */
@RestController
@RequestMapping("/api/v1/public/flow-webhooks")
public class PublicFlowWebhookController {

    static final int MAX_BODY_BYTES = 256 * 1024;

    private final InboundWebhookService service;
    private final ObjectMapper json;

    public PublicFlowWebhookController(InboundWebhookService service, ObjectMapper json) {
        this.service = service;
        this.json = json;
    }

    @PostMapping("/{token}")
    public ResponseEntity<Map<String, String>> receive(@PathVariable String token,
                                                       @RequestBody(required = false) String body) {
        if (body != null && body.length() > MAX_BODY_BYTES) {
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(Map.of("status", "too_large"));
        }
        Object payload;
        try {
            payload = body == null || body.isBlank() ? Map.of() : json.readValue(body, Object.class);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("status", "invalid_json"));
        }
        return switch (service.receive(token, payload, body)) {
            case ACCEPTED -> ResponseEntity.ok(Map.of("status", "received"));
            case PAUSED -> ResponseEntity.accepted().body(Map.of("status", "paused"));
            case NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("status", "not_found"));
        };
    }
}
