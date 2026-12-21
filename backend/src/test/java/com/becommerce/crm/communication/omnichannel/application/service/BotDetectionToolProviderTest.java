package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import org.junit.jupiter.api.Test;

import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BotDetectionToolProviderTest {

    private final AutomatedSenderGuard guard = mock(AutomatedSenderGuard.class);
    private final BotDetectionToolProvider provider = new BotDetectionToolProvider(guard);
    private final AgentToolSession session = new AgentToolSession(UUID.randomUUID(), UUID.randomUUID(),
            UUID.randomUUID(), null, "5534999990000", "Fulano", UUID.randomUUID());

    @Test
    void agentSuspicionHandsConversationToTeamAndNeverIgnoresTheNumber() {
        String result = provider.execute(session, new AiProvider.ToolCall("1",
                BotDetectionToolProvider.HAND_TO_TEAM, Map.of("motivo", "mensagem pessoal")));

        verify(guard).handToTeam(session.companyId(), session.conversationId(), "5534999990000",
                "agente: mensagem pessoal");
        verify(guard, never()).ignore(any(), any(), any(), any());
        assertTrue(result.contains(BotDetectionToolProvider.SILENCE));
    }

    @Test
    void toolIsNamedForTheTeamHandoff() {
        assertEquals(BotDetectionToolProvider.HAND_TO_TEAM, provider.definitions().get(0).name());
        assertEquals("deixar_com_equipe", provider.definitions().get(0).name());
    }

    @Test
    void notAvailableRightAfterTheTeamReturnedTheConversationToAi() {
        ConversationEventRepository events = mock(ConversationEventRepository.class);
        provider.setEventRepository(events);
        AgentConfig agent = mock(AgentConfig.class);
        when(events.lastAt(session.companyId(), session.conversationId(), ConversationEventType.RETURNED_TO_ASSISTANT))
                .thenReturn(Optional.of(LocalDateTime.now().minusMinutes(5)));

        assertFalse(provider.isAvailable(agent, session));
    }

    @Test
    void availableAgainAfterTheGracePeriodOrWithoutReturn() {
        ConversationEventRepository events = mock(ConversationEventRepository.class);
        provider.setEventRepository(events);
        AgentConfig agent = mock(AgentConfig.class);
        when(events.lastAt(session.companyId(), session.conversationId(), ConversationEventType.RETURNED_TO_ASSISTANT))
                .thenReturn(Optional.of(LocalDateTime.now().minusHours(25)));
        assertTrue(provider.isAvailable(agent, session));

        when(events.lastAt(session.companyId(), session.conversationId(), ConversationEventType.RETURNED_TO_ASSISTANT))
                .thenReturn(Optional.empty());
        assertTrue(provider.isAvailable(agent, session));
    }
}
