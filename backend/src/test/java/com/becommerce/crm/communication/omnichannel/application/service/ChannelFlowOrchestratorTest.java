package com.becommerce.crm.communication.omnichannel.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.becommerce.crm.communication.omnichannel.application.dto.FlowStep;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowStep.Type;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChannelFlowOrchestratorTest {

    private static FlowStep step(Type type) {
        return new FlowStep(type, "oi", 1, UUID.randomUUID(), UUID.randomUUID());
    }

    @Test
    void setorOuResponsavelSemDevolverParaIaFicaComPessoas() {
        assertThat(ChannelFlowOrchestrator.handedToPeople(List.of(step(Type.MESSAGE), step(Type.QUEUE)))).isTrue();
        assertThat(ChannelFlowOrchestrator.handedToPeople(List.of(step(Type.ASSIGN), step(Type.RETURN_TO_AI))))
                .isFalse();
        assertThat(ChannelFlowOrchestrator.handedToPeople(List.of(step(Type.MESSAGE)))).isFalse();
    }
}
