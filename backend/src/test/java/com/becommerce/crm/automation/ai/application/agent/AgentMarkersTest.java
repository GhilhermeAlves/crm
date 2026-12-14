package com.becommerce.crm.automation.ai.application.agent;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AgentMarkersTest {

    @Test
    void stripsMarkersAndFlagsThem() {
        AgentMarkers.Parsed p = AgentMarkers.parse("Vou confirmar com a equipe e te retorno. [[SEM_RESPOSTA]]");
        assertThat(p.text()).isEqualTo("Vou confirmar com a equipe e te retorno.");
        assertThat(p.unanswered()).isTrue();
        assertThat(p.handoff()).isFalse();

        AgentMarkers.Parsed h = AgentMarkers.parse("Agendado! [[PROXIMO_AGENTE]]");
        assertThat(h.text()).isEqualTo("Agendado!");
        assertThat(h.handoff()).isTrue();
    }

    @Test
    void plainReplyIsUntouched() {
        AgentMarkers.Parsed p = AgentMarkers.parse("Olá! Como posso ajudar?");
        assertThat(p.text()).isEqualTo("Olá! Como posso ajudar?");
        assertThat(p.unanswered()).isFalse();
        assertThat(p.handoff()).isFalse();
    }

    @org.junit.jupiter.api.Test
    void removesInventedMarkers() {
        AgentMarkers.Parsed p = AgentMarkers.parse("Vou ver os horários. [[CONSULTAR_HORARIOS_LIVRES]]");
        assertThat(p.text()).isEqualTo("Vou ver os horários.");
        assertThat(p.unanswered()).isFalse();
    }
}
