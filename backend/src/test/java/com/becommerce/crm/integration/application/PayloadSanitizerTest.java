package com.becommerce.crm.integration.application;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PayloadSanitizerTest {

    @Test
    @SuppressWarnings("unchecked")
    void removesMessageTextAndMasksSecrets() {
        Map<String, Object> payload = Map.of(
                "pedido", "123",
                "cliente", Map.of("telefone", "5511999990000", "Message", "meu cartão é 1234"),
                "mensagens", List.of(Map.of("text", "oi")),
                "api_key", "segredo");

        Map<String, Object> out = (Map<String, Object>) PayloadSanitizer.sanitize(payload);

        assertThat(out.get("pedido")).isEqualTo("123");
        assertThat(((Map<String, Object>) out.get("cliente")).get("Message")).isEqualTo("[removido]");
        assertThat(out.get("mensagens")).isEqualTo("[removido]");
        assertThat(out.get("api_key")).isEqualTo("***");
        assertThat(out.toString()).doesNotContain("cartão", "oi", "segredo");
    }

    @Test
    void longStringsAreTruncated() {
        Object out = PayloadSanitizer.sanitize(Map.of("x", "a".repeat(1000)));
        assertThat(out.toString().length()).isLessThan(300);
    }
}
