package com.becommerce.crm.integration.application;

import org.junit.jupiter.api.Test;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TemplateVariableResolverTest {

    private final TemplateVariableResolver resolver = new TemplateVariableResolver();
    private final TemplateVariableResolver.Context ctx = new TemplateVariableResolver.Context(
            Map.of("nome", "Ana Souza", "telefone", "5511999990000"),
            Map.of("texto", "quero agendar"),
            Map.of("resposta", Map.of("status", "PAGO", "itens", List.of(Map.of("nome", "Limpeza")))));

    @Test
    void replacesContactMessageAndVariables() {
        assertThat(resolver.resolve("Oi {{contato.nome}}, pedido {{ variavel.resposta.status }}: {{mensagem.texto}}", ctx))
                .isEqualTo("Oi Ana Souza, pedido PAGO: quero agendar");
    }

    @Test
    void readsListIndexes() {
        assertThat(resolver.resolve("{{variavel.resposta.itens.0.nome}}", ctx)).isEqualTo("Limpeza");
    }

    @Test
    void unknownVariableBecomesEmpty() {
        assertThat(resolver.resolve("[{{variavel.nao.existe}}][{{outro.x}}]", ctx)).isEqualTo("[][]");
    }

    @Test
    void encoderIsAppliedToValuesOnly() {
        String url = resolver.resolve("https://api.x.com/c?nome={{contato.nome}}", ctx,
                s -> URLEncoder.encode(s, StandardCharsets.UTF_8));
        assertThat(url).isEqualTo("https://api.x.com/c?nome=Ana+Souza");
    }

    @Test
    void jsonEscapeKeepsBodyValid() {
        TemplateVariableResolver.Context quotes = new TemplateVariableResolver.Context(
                Map.of("nome", "Ana \"A\"\n"), Map.of(), Map.of());
        String body = resolver.resolve("{\"nome\":\"{{contato.nome}}\"}", quotes, ExternalConnectionService::jsonEscape);
        assertThat(body).isEqualTo("{\"nome\":\"Ana \\\"A\\\"\\n\"}");
    }
}
