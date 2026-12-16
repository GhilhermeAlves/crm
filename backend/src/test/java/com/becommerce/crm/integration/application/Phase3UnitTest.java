package com.becommerce.crm.integration.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.becommerce.crm.integration.infrastructure.PlatformRepository.OutboundRow;
import com.becommerce.crm.shared.integration.IntegrationEvent.Scope;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class Phase3UnitTest {

    private static OutboundRow row(List<UUID> channels, Map<String, String> filters) {
        return new OutboundRow(UUID.randomUUID(), UUID.randomUUID(), "https://x.test", channels, null, filters,
                List.of("deal.created"), "enc", true, null);
    }

    @Test
    void filtrosSaoE_eNumeroVazioValeParaTodos() {
        UUID pipeline = UUID.randomUUID();
        UUID stage = UUID.randomUUID();
        Scope scope = Scope.deal(pipeline, stage, null);
        assertThat(OutboundWebhookService.matches(row(List.of(), Map.of()), scope)).isTrue();
        assertThat(OutboundWebhookService.matches(row(List.of(), Map.of("pipeline_id", pipeline.toString(),
                "stage_id", stage.toString())), scope)).isTrue();
        assertThat(OutboundWebhookService.matches(row(List.of(), Map.of("pipeline_id", pipeline.toString(),
                "stage_id", UUID.randomUUID().toString())), scope)).isFalse();
        assertThat(OutboundWebhookService.matches(row(List.of(), Map.of("assignee_id",
                UUID.randomUUID().toString())), scope)).isFalse();
    }

    @Test
    void numeroEscolhidoFiltraEventosDeCanal() {
        UUID channel = UUID.randomUUID();
        assertThat(OutboundWebhookService.matches(row(List.of(channel), Map.of()), Scope.channel(channel, null)))
                .isTrue();
        assertThat(OutboundWebhookService.matches(row(List.of(channel), Map.of()),
                Scope.channel(UUID.randomUUID(), null))).isFalse();
    }

    @Test
    void assinaturaHmacSha256Conhecida() {
        // RFC 4231, caso 2
        assertThat(OutboundDeliveryConsumer.sign("Jefe", "what do ya want for nothing?"))
                .isEqualTo("5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843");
    }

    @Test
    void pacotesViramPermissoesEVoltam() {
        List<String> perms = ApiKeyService.expand(List.of("contatos", "mcp"));
        assertThat(perms).contains("contact:read", ApiKeyService.MCP_PERMISSION);
        assertThat(ApiKeyService.packagesOf(perms)).containsExactly("contatos", "mcp");
    }

    @Test
    void pacotesDeConsultaNaoGravam() {
        assertThat(ApiKeyService.expand(List.of("atividades", "financeiro", "estoque", "catalogo")))
                .containsExactly("activity:read", "finance:read", "inventory:read", "catalog:read");
    }

    @Test
    void catalogoTemQuinzeGrupos() {
        assertThat(OutboundEventCatalog.GROUPS).hasSize(15);
    }
}
