package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.agent.AgentContextBuilder;
import com.becommerce.crm.automation.ai.application.agent.context.KnowledgeContext;
import com.becommerce.crm.automation.ai.application.port.output.AgentConfigRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentLabRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentLabRepository.TranscriptLine;
import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository;
import com.becommerce.crm.automation.ai.domain.AiAgentValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AgentLabServiceTest {

    private final AgentProfileRepository profiles = mock(AgentProfileRepository.class);
    private final AgentLabRepository lab = mock(AgentLabRepository.class);
    private final AgentLabService service = new AgentLabService(profiles, mock(AgentSettingsRepository.class), lab,
            mock(AgentConfigRepository.class), mock(AgentContextBuilder.class), mock(AiChatFailover.class),
            new ObjectMapper());

    private static TranscriptLine in(String t) {
        return new TranscriptLine(true, t, Instant.now());
    }

    private static TranscriptLine out(String t) {
        return new TranscriptLine(false, t, Instant.now());
    }

    @Test
    void customerTurnsGroupConsecutiveMessages() {
        List<TranscriptLine> lines = List.of(in("oi"), in("tudo bem?"), out("Olá!"), in("preço?"), out("R$ 10"),
                in("obrigado"));

        assertThat(AgentLabService.customerTurns(lines)).containsExactly(1, 3, 5);
    }

    @Test
    void testShowsTheKnowledgeExcerptsThatWentIntoThePrompt() {
        KnowledgeContext knowledge = new KnowledgeContext(List.of(
                new KnowledgeContext.Snippet("Tabela de preços › Pagamento", "Aceitamos Pix e cartão.")));

        assertThat(AgentLabService.sources(knowledge)).singleElement().satisfies(s -> {
            assertThat(s.title()).isEqualTo("Tabela de preços › Pagamento");
            assertThat(s.content()).isEqualTo("Aceitamos Pix e cartão.");
        });
        assertThat(AgentLabService.sources(KnowledgeContext.EMPTY)).isEmpty();
        assertThat(AgentLabService.sources(null)).isEmpty();
    }

    @Test
    void parsesProposedIntentsEvenWithTextAround() {
        var intents = service.parseIntents("Claro! {\"intents\":[{\"name\":\"Preço\",\"description\":\"d\","
                + "\"examples\":[\"quanto custa\"],\"action\":\"a\"},{\"name\":\"\"}]} pronto");

        assertThat(intents).hasSize(1);
        assertThat(intents.get(0).name()).isEqualTo("Preço");
        assertThat(intents.get(0).examples()).containsExactly("quanto custa");
        assertThatThrownBy(() -> service.parseIntents("sem json")).isInstanceOf(AiAgentValidationException.class);
    }

    @Test
    void emptySuiteCannotRun() {
        UUID company = UUID.randomUUID();
        UUID agent = UUID.randomUUID();
        when(profiles.findById(any(), any())).thenReturn(java.util.Optional.of(
                new com.becommerce.crm.automation.ai.domain.AgentProfile(agent, company, "A", null, null, null, null,
                        "x", "ROBOS", null, "VENDAS", List.of(), List.of(), List.of(), false, null, null, true,
                        false, null, null)));
        when(lab.suite(company, agent)).thenReturn(List.of());

        assertThatThrownBy(() -> service.runSuite(company, agent)).isInstanceOf(AiAgentValidationException.class);
    }
}
