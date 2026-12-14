package com.becommerce.crm.communication.omnichannel.application.dto;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FlowStepHttpTest {

    @Test
    void httpStepNeedsConnection() {
        assertThat(new FlowStep(FlowStep.Type.HTTP_REQUEST, null, null, null, null, null, null).problem())
                .contains("conexão");
    }

    @Test
    void httpStepRejectsBadVariableName() {
        assertThat(new FlowStep(FlowStep.Type.HTTP_REQUEST, null, null, null, null, UUID.randomUUID(), "1x y").problem())
                .isNotNull();
    }

    @Test
    void cleanKeepsConnectionAndDefaultsVariable() {
        UUID id = UUID.randomUUID();
        FlowStep clean = new FlowStep(FlowStep.Type.HTTP_REQUEST, "sobra", 5, null, null, id, " ").clean();
        assertThat(clean).isEqualTo(new FlowStep(FlowStep.Type.HTTP_REQUEST, null, null, null, null, id, "resposta"));
    }
}
