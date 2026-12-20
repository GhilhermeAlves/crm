package com.becommerce.crm.automation.ai.application.guardrail;

import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.automation.ai.domain.AgentSettings;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AgentGuardrailsTest {

    private static AgentSettings settings(List<String> forbidden, List<String> apps, boolean shadow) {
        return new AgentSettings("LIGADO", null, "gpt-4o", new BigDecimal("0.20"), "Olá!", "FORMAL", "CURTAS",
                "SEGUIR_CANAL", 10, AgentSettings.BehaviorFlags.DEFAULT, "HORARIO_COMERCIAL_CONTA", "IGNORAR", null,
                forbidden, null, null, shadow, "coral", false, "marin", "normal", List.of(), apps);
    }

    @Test
    void commercialRuleForbiddenTopicsAndAppBlocksComeFirst() {
        List<String> rules = AgentGuardrails.rules(settings(List.of("política"), List.of("PAGAMENTOS", "AGENDA"),
                false));

        assertThat(rules.get(0)).contains(AgentGuardrails.COMMERCIAL_RULE);
        assertThat(rules).anyMatch(r -> r.contains("Não fale sobre: política"));
        assertThat(rules).anyMatch(r -> r.contains("CVV"));
        assertThat(rules).anyMatch(r -> r.contains("fora dos horários livres"));
        assertThat(rules).anyMatch(r -> r.contains("tom formal"));
        assertThat(rules).anyMatch(r -> r.contains("Não use emojis"));
    }

    @Test
    void intentsBecomeRules() {
        String rule = AgentGuardrails.intentRule(new AgentSettings.AgentIntent("Preço", "Quando pergunta valor",
                List.of("Quanto custa?"), "Consulta o catálogo"));

        assertThat(rule).isEqualTo("Intenção \"Preço\" — Quando pergunta valor (ex.: Quanto custa?): Consulta o catálogo.");
    }

    @Test
    void withAGreetingTheModelDoesNotGreetAgain() {
        assertThat(AgentGuardrails.rules(settings(List.of(), List.of(), false)))
                .contains(AgentGuardrails.GREETING_RULE);
    }

    @Test
    void applySetsModelTemperatureAndRuntimeOptions() {
        AgentConfig base = AgentConfig.create(UUID.randomUUID(), true, true, "prompt", "gpt-4o-mini", 0.5, 500, 0,
                1000);
        base.withRouting(UUID.randomUUID(), "Agenda");

        AgentConfig applied = AgentGuardrails.apply(base, settings(List.of(), List.of(), true));

        assertThat(applied.getModel()).isEqualTo("gpt-4o");
        assertThat(applied.getTemperature()).isEqualTo(0.2);
        assertThat(applied.isShadowMode()).isTrue();
        assertThat(applied.getGreetingMessage()).isEqualTo("Olá!");
        assertThat(applied.getMemoryWindow()).isEqualTo(10);
        assertThat(applied.getOutOfHoursAction()).isEqualTo("IGNORAR");
        assertThat(applied.getHandoffTargetName()).isEqualTo("Agenda");
        assertThat(applied.getBehavior().rules().get(0)).contains("EXCLUSIVAMENTE");
    }

    @Test
    void allTenAppCategoriesHaveBlocks() {
        assertThat(AgentAppCategories.all()).hasSize(10)
                .allSatisfy(c -> assertThat(c.neverDo()).isNotEmpty());
    }
}
