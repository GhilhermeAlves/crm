package com.becommerce.crm.communication.teamchat.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.communication.omnichannel.application.service.MonitorService;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.communication.teamchat.application.dto.CreateTeamChatRequest;
import com.becommerce.crm.communication.teamchat.application.dto.TeamMessageResponse;
import com.becommerce.crm.communication.teamchat.application.port.output.TeamChatNotifier;
import com.becommerce.crm.communication.teamchat.application.port.output.TeamChatRepository;
import com.becommerce.crm.communication.teamchat.application.port.output.TeamChatRepository.Chat;
import com.becommerce.crm.communication.teamchat.application.port.output.TeamChatRepository.Member;
import com.becommerce.crm.communication.teamchat.domain.TeamChatKind;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TeamChatServiceTest {

    private final TeamChatRepository chats = mock(TeamChatRepository.class);
    private final InboxAgentRepository team = mock(InboxAgentRepository.class);
    private final TeamChatNotifier notifier = mock(TeamChatNotifier.class);
    private final TeamChatService service = new TeamChatService(chats, team, mock(MonitorService.class), notifier);

    private final UUID companyId = UUID.randomUUID();
    private final UUID ana = UUID.randomUUID();
    private final UUID bruno = UUID.randomUUID();
    private final UUID carla = UUID.randomUUID();
    private final UUID chatId = UUID.randomUUID();
    private final Actor actor = new Actor(ana, "Ana");

    @BeforeEach
    void setUp() {
        when(team.findActive(companyId)).thenReturn(List.of(new AgentOption(ana, "Ana"),
                new AgentOption(bruno, "Bruno"), new AgentOption(carla, "Carla")));
        when(chats.findForMember(any(), any(), any())).thenReturn(Optional.empty());
    }

    private void chat(TeamChatKind kind, UUID createdBy, UUID... members) {
        Chat chat = new Chat(chatId, kind, "Recepção", createdBy, null, null, null, 0);
        for (UUID member : members) {
            when(chats.findForMember(companyId, chatId, member)).thenReturn(Optional.of(chat));
        }
        when(chats.findMembers(any(), any())).thenReturn(Map.of(chatId,
                java.util.Arrays.stream(members).map(id -> new Member(id, "x")).toList()));
        when(chats.findByMember(companyId, ana)).thenReturn(List.of(chat));
    }

    @Test
    void quemNaoParticipaNaoLeNemEscreve() {
        chat(TeamChatKind.GROUP, bruno, bruno, carla);
        assertThrows(OmnichannelNotFoundException.class, () -> service.messages(companyId, chatId, ana, null));
        assertThrows(OmnichannelNotFoundException.class, () -> service.send(companyId, chatId, "Oi", actor));
        assertThrows(OmnichannelNotFoundException.class, () -> service.markRead(companyId, chatId, ana, 9));
        assertThrows(OmnichannelNotFoundException.class,
                () -> service.addMembers(companyId, chatId, ana, List.of(ana)));
        verify(chats, never()).findMessages(any(), any(), any(), org.mockito.ArgumentMatchers.anyInt());
        verify(chats, never()).addMembers(any(), any(), any(), any());
        verify(chats, never()).markRead(any(), any(), any(), anyLong());
    }

    @Test
    void enviarAvisaTodosEMarcaComoLidaParaQuemEscreveu() {
        chat(TeamChatKind.DIRECT, ana, ana, bruno);
        when(chats.addMessage(eq(companyId), eq(chatId), eq(ana), eq("Ana"), eq("Oi"), any()))
                .thenReturn(new TeamMessageResponse(UUID.randomUUID(), 7, ana, "Ana", "Oi", LocalDateTime.now()));
        service.send(companyId, chatId, " Oi ", actor);
        verify(chats).markRead(companyId, chatId, ana, 7);
        verify(notifier).changed(companyId, chatId, Set.of(ana, bruno));
    }

    @Test
    void soPessoasAtivasDaEmpresaParticipam() {
        UUID deFora = UUID.randomUUID();
        assertThrows(OmnichannelValidationException.class, () -> service.create(companyId,
                new CreateTeamChatRequest(TeamChatKind.DIRECT, null, List.of(deFora)), actor));
        chat(TeamChatKind.GROUP, ana, ana);
        assertThrows(OmnichannelValidationException.class,
                () -> service.addMembers(companyId, chatId, ana, List.of(deFora)));
        // Quem administra a plataforma, mas não é desta empresa, também não entra.
        assertThrows(OmnichannelValidationException.class, () -> service.create(companyId,
                new CreateTeamChatRequest(TeamChatKind.DIRECT, null, List.of(bruno)), new Actor(deFora, "Suporte")));
    }

    @Test
    void grupoPrecisaDeNomeEDeMaisAlguem() {
        assertThrows(OmnichannelValidationException.class, () -> service.create(companyId,
                new CreateTeamChatRequest(TeamChatKind.GROUP, " ", List.of(bruno)), actor));
        assertThrows(OmnichannelValidationException.class, () -> service.create(companyId,
                new CreateTeamChatRequest(TeamChatKind.GROUP, "Eu", List.of(ana)), actor));
        when(chats.createGroup(eq(companyId), eq("Vendas"), eq(ana), any())).thenReturn(chatId);
        assertEquals(chatId, service.create(companyId,
                new CreateTeamChatRequest(TeamChatKind.GROUP, " Vendas ", List.of(bruno)), actor));
        verify(chats).addMembers(eq(companyId), eq(chatId), eq(Set.of(ana, bruno)), any());
    }

    @Test
    void conversaDiretaNaoRecebeOutrasPessoas() {
        chat(TeamChatKind.DIRECT, ana, ana, bruno);
        assertThrows(OmnichannelConflictException.class,
                () -> service.addMembers(companyId, chatId, ana, List.of(carla)));
        assertThrows(OmnichannelConflictException.class,
                () -> service.removeMember(companyId, chatId, ana, bruno));
    }

    @Test
    void soQuemCriouTiraOutros_masCadaUmPodeSair() {
        chat(TeamChatKind.GROUP, bruno, ana, bruno, carla);
        assertThrows(AccessDeniedException.class, () -> service.removeMember(companyId, chatId, ana, carla));
        service.removeMember(companyId, chatId, ana, ana);
        service.removeMember(companyId, chatId, bruno, carla);
        verify(chats).removeMember(companyId, chatId, ana);
        verify(chats).removeMember(companyId, chatId, carla);
    }

    @Test
    void semQuemCriou_qualquerParticipanteAdministra() {
        chat(TeamChatKind.GROUP, bruno, ana, carla);
        service.removeMember(companyId, chatId, ana, carla);
        verify(chats).removeMember(companyId, chatId, carla);
    }

    @Test
    void conversaDiretaMostraONomeDaOutraPessoa() {
        chat(TeamChatKind.DIRECT, ana, ana, bruno);
        when(chats.findMembers(any(), any())).thenReturn(Map.of(chatId,
                List.of(new Member(ana, "Ana"), new Member(bruno, "Bruno"))));
        assertEquals("Bruno", service.list(companyId, ana).getFirst().name());
    }

    @Test
    void apagarConversaAvisaTodosOsParticipantes() {
        chat(TeamChatKind.GROUP, bruno, ana, bruno, carla);
        service.delete(companyId, chatId, ana);
        verify(chats).delete(companyId, chatId);
        verify(notifier).changed(companyId, chatId, Set.of(ana, bruno, carla));
    }

    @Test
    void quemNaoParticipaNaoApagaAConversa() {
        chat(TeamChatKind.DIRECT, bruno, bruno, carla);
        assertThrows(OmnichannelNotFoundException.class, () -> service.delete(companyId, chatId, ana));
        verify(chats, never()).delete(any(), any());
    }
}
