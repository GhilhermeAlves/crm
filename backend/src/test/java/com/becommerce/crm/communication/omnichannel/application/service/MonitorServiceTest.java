package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.MonitorSummaryResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.PresenceState;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.MonitorRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.PresenceRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.PresenceRepository.Presence;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MonitorServiceTest {

    private final MonitorRepository monitor = mock(MonitorRepository.class);
    private final PresenceRepository presence = mock(PresenceRepository.class);
    private final InboxAgentRepository agents = mock(InboxAgentRepository.class);
    private final MonitorService service = new MonitorService(monitor, presence, agents);
    private final UUID company = UUID.randomUUID();
    private final UUID ana = UUID.randomUUID();
    private final UUID bruno = UUID.randomUUID();
    private final UUID caio = UUID.randomUUID();
    private final UUID former = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        when(agents.findActive(company)).thenReturn(List.of(new AgentOption(ana, "Ana"),
                new AgentOption(bruno, "Bruno"), new AgentOption(caio, "Caio")));
        when(presence.findSeenAfter(eq(company), any())).thenReturn(List.of(new Presence(bruno, false),
                new Presence(caio, true), new Presence(former, false)));
    }

    private static ConversationResponse conversation(UUID assignee) {
        return new ConversationResponse(UUID.randomUUID(), null, null, "5511", null, null, null, null, 0, null, null,
                null, null, null, null, assignee, assignee == null ? null : "Pessoa", null, null, null, false);
    }

    @Test
    void quadroSeparaFilaEPessoas_conectadosPrimeiro() {
        ConversationResponse waiting = conversation(null);
        ConversationResponse ofAna = conversation(ana);
        ConversationResponse orphan = conversation(former);
        when(monitor.activeConversations(eq(company), any(), anyInt())).thenReturn(List.of(waiting, ofAna, orphan));

        var board = service.board(company);

        assertEquals(List.of(waiting), board.queue());
        assertEquals(List.of(bruno, caio, ana, former), board.agents().stream().map(a -> a.userId()).toList());
        assertEquals(List.of(PresenceState.ONLINE, PresenceState.PAUSED, PresenceState.OFFLINE,
                PresenceState.OFFLINE), board.agents().stream().map(a -> a.presence()).toList());
        assertEquals(List.of(ofAna), board.agents().get(2).conversations());
        assertFalse(board.truncated());
    }

    @Test
    void avisaQuandoHaMaisConversasDoQueMostra() {
        when(monitor.activeConversations(eq(company), any(), anyInt()))
                .thenReturn(Collections.nCopies(MonitorService.BOARD_LIMIT + 1, conversation(null)));
        var board = service.board(company);
        assertTrue(board.truncated());
        assertEquals(MonitorService.BOARD_LIMIT, board.queue().size());
    }

    @Test
    void contaSoPessoasAtivasDaEquipe() {
        when(monitor.summary(eq(company), any())).thenReturn(
                new MonitorSummaryResponse(1, 2, 3, 4, 5, null, 6, null, null, 7, 0, 0));
        var summary = service.summary(company);
        assertEquals(1, summary.online());
        assertEquals(1, summary.paused());
        assertEquals(1, summary.waiting());
    }
}
