package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolbox;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SchedulingToolProviderTest {

    private final UUID companyId = UUID.randomUUID();

    @Test
    void semTipoDeConsultaNaoExpoeFerramentasEProibeCitarHorarios() {
        WhatsAppSchedulingTools tools = mock(WhatsAppSchedulingTools.class);
        when(tools.bookableTypes(companyId)).thenReturn(List.of());
        AgentToolbox toolbox = new AgentToolbox(List.of(new SchedulingToolProvider(tools)));
        AgentToolSession session = new AgentToolSession(companyId, UUID.randomUUID(), UUID.randomUUID(), null,
                "5534999990000", "Maria", UUID.randomUUID());

        var context = toolbox.available(mock(AgentConfig.class), session);

        assertTrue(context.definitions().isEmpty());
        assertEquals(List.of(SchedulingToolProvider.NO_AGENDA_GUIDANCE), context.guidance());
    }
}
