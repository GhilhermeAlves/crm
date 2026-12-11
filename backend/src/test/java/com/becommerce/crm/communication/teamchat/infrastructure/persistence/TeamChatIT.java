package com.becommerce.crm.communication.teamchat.infrastructure.persistence;

import com.becommerce.crm.shared.RealSchemaDatabase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import com.becommerce.crm.communication.teamchat.application.dto.TeamMessageResponse;
import com.becommerce.crm.communication.teamchat.application.port.output.TeamChatRepository.Chat;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Chat interno no esquema real (V186): não lidas, histórico e isolamento. */
@Testcontainers
class TeamChatIT {

    private final LocalDateTime now = LocalDateTime.of(2026, 12, 10, 10, 0);

    private UUID company;
    private UUID ana;
    private UUID bruno;
    private UUID carla;
    private TeamChatRepositoryImpl chats;

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
    }

    @BeforeEach
    void data() {
        company = RealSchemaDatabase.company("Empresa A");
        ana = RealSchemaDatabase.user(company, "Ana", "ACTIVE", "ACTIVE");
        bruno = RealSchemaDatabase.user(company, "Bruno", "ACTIVE", "ACTIVE");
        carla = RealSchemaDatabase.user(company, "Carla", "ACTIVE", "ACTIVE");
        TenantContext.setCompanyId(company);
        chats = new TeamChatRepositoryImpl(RealSchemaDatabase.app());
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    private TeamMessageResponse say(UUID chat, UUID author, String body) {
        return chats.addMessage(company, chat, author, "Autor", body, now);
    }

    private long unread(UUID chat, UUID user) {
        return chats.findForMember(company, chat, user).orElseThrow().unread();
    }

    @Test
    void conversaDiretaEUmaSoParaOPar() {
        UUID first = chats.openDirect(company, ana, bruno, now);
        assertEquals(first, chats.openDirect(company, bruno, ana, now));
        assertNotEquals(first, chats.openDirect(company, ana, carla, now));
        assertEquals(List.of("Ana", "Bruno"), chats.findMembers(company, List.of(first)).get(first).stream()
                .map(m -> m.name()).toList());
    }

    @Test
    void naoLidasContamSoOQueOsOutrosEscreveramDepoisDaLeitura() {
        UUID chat = chats.openDirect(company, ana, bruno, now);
        assertNull(chats.findForMember(company, chat, ana).orElseThrow().lastMessageAt());
        TeamMessageResponse first = say(chat, bruno, "Oi");
        say(chat, bruno, "Tudo bem?");
        assertEquals(2, unread(chat, ana));
        assertEquals(0, unread(chat, bruno));

        chats.markRead(company, chat, ana, first.seq());
        assertEquals(1, unread(chat, ana));
        chats.markRead(company, chat, ana, Long.MAX_VALUE);
        chats.markRead(company, chat, ana, 0);
        assertEquals(0, unread(chat, ana));
        // Ler "até o infinito" não esconde a próxima.
        say(chat, bruno, "Nova");
        assertEquals(1, unread(chat, ana));
        assertEquals("Nova", chats.findForMember(company, chat, ana).orElseThrow().lastMessage());
    }

    @Test
    void quemEntraVeOHistoricoSemNaoLidas_eQuemSaiPerdeOAcesso() {
        UUID group = chats.createGroup(company, "Recepção", ana, now);
        chats.addMembers(company, group, List.of(ana, bruno), now);
        say(group, ana, "Primeira");
        assertTrue(chats.findForMember(company, group, carla).isEmpty());

        chats.addMembers(company, group, List.of(carla, bruno), now);
        assertEquals(0, unread(group, carla));
        assertEquals(1, unread(group, bruno));
        assertEquals(1, chats.findMessages(company, group, null, 10).size());

        chats.removeMember(company, group, carla);
        assertTrue(chats.findByMember(company, carla).stream().map(Chat::id).noneMatch(group::equals));
    }

    @Test
    void mensagensVemEmOrdemEPorPagina() {
        UUID chat = chats.openDirect(company, ana, bruno, now);
        for (int i = 1; i <= 5; i++) {
            say(chat, ana, "m" + i);
        }
        List<TeamMessageResponse> last = chats.findMessages(company, chat, null, 2);
        assertEquals(List.of("m4", "m5"), last.stream().map(TeamMessageResponse::body).toList());
        assertEquals(List.of("m2", "m3"), chats.findMessages(company, chat, last.getFirst().seq(), 2).stream()
                .map(TeamMessageResponse::body).toList());
    }

    @Test
    void outraEmpresaNaoVeNada() {
        UUID chat = chats.openDirect(company, ana, bruno, now);
        say(chat, ana, "segredo");
        TenantContext.setCompanyId(RealSchemaDatabase.company("Empresa B"));
        assertTrue(chats.findMessages(company, chat, null, 10).isEmpty());
        assertTrue(chats.findByMember(company, ana).isEmpty());
        assertTrue(chats.findMembers(company, List.of(chat)).isEmpty());
    }
}
