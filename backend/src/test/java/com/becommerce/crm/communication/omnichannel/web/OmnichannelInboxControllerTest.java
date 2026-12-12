package com.becommerce.crm.communication.omnichannel.web;

import com.becommerce.crm.shared.application.dto.PageResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationDetailResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxFilter;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxListResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxTab;
import com.becommerce.crm.communication.omnichannel.application.port.input.OmnichannelInboxUseCase;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.ConversationMode;
import com.becommerce.crm.communication.omnichannel.domain.ConversationStatus;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import com.becommerce.crm.shared.web.handler.GlobalExceptionHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class OmnichannelInboxControllerTest {

    private static final UUID COMPANY_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final UUID USER_ID = UUID.fromString("974bbedb-298d-4ec6-a037-514b24c248e4");

    @Mock private OmnichannelInboxUseCase inboxUseCase;
    @Mock private com.becommerce.crm.communication.omnichannel.application.service.InboxBulkService bulkService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        OmnichannelInboxController controller = new OmnichannelInboxController(inboxUseCase, bulkService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void login(List<String> permissions) {
        CurrentUser principal = new CurrentUser(
                USER_ID, "admin@empresa.com", COMPANY_ID, COMPANY_ID,
                List.of("ADMIN"), permissions,
                "keycloak-sub", null, "keycloak", "Admin", "ADMIN");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        principal, null,
                        principal.permissions().stream().map(SimpleGrantedAuthority::new).toList()));
    }

    private ConversationResponse response(UUID conversationId, ConversationMode mode) {
        return new ConversationResponse(conversationId, UUID.randomUUID(), UUID.randomUUID(),
                "+5511999998888", ConversationStatus.OPEN, mode, LocalDateTime.now(),
                "Bom dia!", 1, LocalDateTime.now(), "Maria Souza", null, "suporte", null, null,
                mode == ConversationMode.HUMAN ? USER_ID : null, null, null, null, null, false);
    }

    @Test
    void reiniciarIa_registraQuemPediu() throws Exception {
        login(List.of("omnichannel:takeover"));
        UUID convId = UUID.randomUUID();
        when(inboxUseCase.restartAi(org.mockito.ArgumentMatchers.eq(COMPANY_ID),
                org.mockito.ArgumentMatchers.eq(convId), org.mockito.ArgumentMatchers.any()))
                .thenReturn(response(convId, ConversationMode.AUTOMATIC));

        mockMvc.perform(post("/api/v1/omnichannel/inbox/{id}/restart-ai", convId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(convId.toString()));
    }

    @Test
    void fixarESoltar_valemSoParaQuemPede() throws Exception {
        login(List.of("omnichannel:read"));
        UUID convId = UUID.randomUUID();

        mockMvc.perform(put("/api/v1/omnichannel/inbox/{id}/pin", convId)).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/omnichannel/inbox/{id}/pin", convId)).andExpect(status().isNoContent());

        org.mockito.Mockito.verify(inboxUseCase).setPinned(COMPANY_ID, convId, USER_ID, true);
        org.mockito.Mockito.verify(inboxUseCase).setPinned(COMPANY_ID, convId, USER_ID, false);
    }

    @Test
    void shouldListConversations() throws Exception {
        login(List.of("omnichannel:read"));
        UUID convId = UUID.randomUUID();
        when(inboxUseCase.listConversations(COMPANY_ID, USER_ID, InboxFilter.none(), 0, 20))
                .thenReturn(new InboxListResponse(List.of(response(convId, ConversationMode.AUTOMATIC)),
                        0, 20, 1, 1, Map.of(InboxTab.AI, 1L)));

        mockMvc.perform(get("/api/v1/omnichannel/inbox?page=0&size=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].mode").value("AUTOMATIC"))
                .andExpect(jsonPath("$.content[0].contactName").value("Maria Souza"))
                .andExpect(jsonPath("$.content[0].isGroup").value(false))
                .andExpect(jsonPath("$.counts.AI").value(1))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void shouldPassTabSearchAndChannelFilters() throws Exception {
        login(List.of("omnichannel:read"));
        UUID channelId = UUID.randomUUID();
        InboxFilter filter = new InboxFilter(InboxTab.PENDING, "maria", channelId, ChannelType.WHATSAPP, null, true);
        when(inboxUseCase.listConversations(COMPANY_ID, USER_ID, filter, 0, 50))
                .thenReturn(new InboxListResponse(List.of(), 0, 50, 0, 0, Map.of()));

        mockMvc.perform(get("/api/v1/omnichannel/inbox")
                        .param("pageSize", "50").param("tab", "PENDING").param("q", "maria")
                        .param("channelId", channelId.toString()).param("channelType", "WHATSAPP")
                        .param("sort", "OLDEST"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void shouldGetConversationDetail() throws Exception {
        login(List.of("omnichannel:read"));
        UUID convId = UUID.randomUUID();
        when(inboxUseCase.getConversation(COMPANY_ID, convId, 0, 30))
                .thenReturn(new ConversationDetailResponse(convId, UUID.randomUUID(), UUID.randomUUID(),
                        "+5511999998888", ConversationStatus.OPEN, ConversationMode.AUTOMATIC,
                        LocalDateTime.now(), 1, PageResponse.of(List.of(), 0, 20, 0), null, null, "suporte",
                        null, null, null, null, null, null, null, false, LocalDateTime.now(), null,
                        null));

        mockMvc.perform(get("/api/v1/omnichannel/inbox/" + convId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("AUTOMATIC"));
    }

    @Test
    void shouldTakeoverConversation() throws Exception {
        login(List.of("omnichannel:takeover"));
        UUID convId = UUID.randomUUID();
        when(inboxUseCase.takeover(eq(COMPANY_ID), eq(convId), any(Actor.class))).thenReturn(response(convId, ConversationMode.HUMAN));

        mockMvc.perform(post("/api/v1/omnichannel/inbox/" + convId + "/takeover"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("HUMAN"));
    }

    @Test
    void shouldReleaseConversation() throws Exception {
        login(List.of("omnichannel:takeover"));
        UUID convId = UUID.randomUUID();
        when(inboxUseCase.release(eq(COMPANY_ID), eq(convId), any(Actor.class))).thenReturn(response(convId, ConversationMode.AUTOMATIC));

        mockMvc.perform(post("/api/v1/omnichannel/inbox/" + convId + "/release"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("AUTOMATIC"));
    }

    @Test
    void allTab_shouldBeAllowedForWhoManagesTheInbox() throws Exception {
        login(List.of("omnichannel:read", "omnichannel:update"));
        UUID queueId = UUID.randomUUID();
        InboxFilter filter = new InboxFilter(InboxTab.ALL, null, null, null, queueId, false);
        when(inboxUseCase.listConversations(COMPANY_ID, USER_ID, filter, 0, 20))
                .thenReturn(new InboxListResponse(List.of(), 0, 20, 0, 0, Map.of()));

        mockMvc.perform(get("/api/v1/omnichannel/inbox")
                        .param("tab", "ALL").param("queueId", queueId.toString()))
                .andExpect(status().isOk());
    }

    @Test
    void allTab_shouldBeForbiddenForAgents() throws Exception {
        CurrentUser agent = new CurrentUser(USER_ID, "agente@empresa.com", COMPANY_ID, COMPANY_ID,
                List.of("AGENT"), List.of("omnichannel:read", "omnichannel:send"),
                "keycloak-sub", null, "keycloak", "Agente", "MEMBER");
        assertFalse(OmnichannelInboxController.canSeeAll(agent));

        CurrentUser crmAdmin = new CurrentUser(USER_ID, "admin@empresa.com", COMPANY_ID, COMPANY_ID,
                List.of("CRM_ADMIN"), List.of(), "keycloak-sub", null, "keycloak", "Admin", "ADMIN");
        assertTrue(OmnichannelInboxController.canSeeAll(crmAdmin));
    }

    @Test
    void shouldMoveConversationToQueue() throws Exception {
        login(List.of("omnichannel:send"));
        UUID convId = UUID.randomUUID();
        UUID queueId = UUID.randomUUID();
        when(inboxUseCase.moveToQueue(eq(COMPANY_ID), eq(convId), eq(queueId), any(Actor.class)))
                .thenReturn(response(convId, ConversationMode.AUTOMATIC));

        mockMvc.perform(post("/api/v1/omnichannel/inbox/" + convId + "/queue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"queueId\":\"" + queueId + "\"}"))
                .andExpect(status().isOk());
        verify(inboxUseCase).moveToQueue(eq(COMPANY_ID), eq(convId), eq(queueId), any(Actor.class));
    }

    @Test
    void shouldAcceptConversation() throws Exception {
        login(List.of("omnichannel:send"));
        UUID convId = UUID.randomUUID();
        when(inboxUseCase.accept(eq(COMPANY_ID), eq(convId), any(Actor.class))).thenReturn(response(convId, ConversationMode.HUMAN));

        mockMvc.perform(post("/api/v1/omnichannel/inbox/" + convId + "/accept"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("HUMAN"))
                .andExpect(jsonPath("$.assigneeId").value(USER_ID.toString()));
    }

    @Test
    void shouldResolveConversation() throws Exception {
        login(List.of("omnichannel:update"));
        UUID convId = UUID.randomUUID();
        when(inboxUseCase.resolve(eq(COMPANY_ID), eq(convId), isNull(), any(Actor.class))).thenReturn(response(convId, ConversationMode.AUTOMATIC));

        mockMvc.perform(post("/api/v1/omnichannel/inbox/" + convId + "/resolve"))
                .andExpect(status().isOk());
        verify(inboxUseCase).resolve(eq(COMPANY_ID), eq(convId), isNull(), any(Actor.class));
    }

    @Test
    void shouldSearchInsideConversation() throws Exception {
        login(List.of("omnichannel:read"));
        UUID convId = UUID.randomUUID();
        UUID messageId = UUID.randomUUID();
        when(inboxUseCase.searchMessages(COMPANY_ID, convId, "laudo")).thenReturn(List.of(
                new com.becommerce.crm.communication.omnichannel.application.dto.MessageSearchResult(
                        messageId, LocalDateTime.now(), 42)));

        mockMvc.perform(get("/api/v1/omnichannel/inbox/" + convId + "/messages/search").param("q", "laudo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(messageId.toString()))
                .andExpect(jsonPath("$[0].position").value(42));
    }

    @Test
    void shouldSnoozeConversation() throws Exception {
        login(List.of("omnichannel:update"));
        UUID convId = UUID.randomUUID();
        when(inboxUseCase.snooze(eq(COMPANY_ID), eq(convId), any(LocalDateTime.class), any(Actor.class)))
                .thenReturn(response(convId, ConversationMode.AUTOMATIC));

        mockMvc.perform(post("/api/v1/omnichannel/inbox/" + convId + "/snooze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"until\":\"2099-01-01T10:00:00\"}"))
                .andExpect(status().isOk());
        verify(inboxUseCase).snooze(eq(COMPANY_ID), eq(convId), eq(LocalDateTime.of(2099, 1, 1, 10, 0)), any(Actor.class));
    }

    @Test
    void shouldRejectSnoozeInThePast() throws Exception {
        login(List.of("omnichannel:update"));
        UUID convId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/omnichannel/inbox/" + convId + "/snooze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"until\":\"2000-01-01T10:00:00\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(inboxUseCase);
    }

    @Test
    void retry_usaAEmpresaDoUsuario() throws Exception {
        login(List.of("omnichannel:send"));
        UUID conversationId = UUID.randomUUID();
        UUID messageId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/omnichannel/inbox/{c}/messages/{m}/retry", conversationId, messageId))
                .andExpect(status().isOk());

        verify(inboxUseCase).retry(COMPANY_ID, conversationId, messageId);
    }

    @Test
    void assign_exigeDestino_eEncaminha() throws Exception {
        login(List.of("omnichannel:takeover"));
        UUID conversationId = UUID.randomUUID();
        UUID target = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/omnichannel/inbox/{c}/assign", conversationId)
                        .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/omnichannel/inbox/{c}/assign", conversationId)
                        .contentType("application/json").content("{\"userId\":\"" + target + "\"}"))
                .andExpect(status().isOk());

        verify(inboxUseCase).assign(eq(COMPANY_ID), eq(conversationId), eq(target), any(Actor.class));
    }

    @Test
    void agents_naoSeConfundeComOIdDaConversa() throws Exception {
        login(List.of("omnichannel:takeover"));

        mockMvc.perform(get("/api/v1/omnichannel/inbox/agents")).andExpect(status().isOk());

        verify(inboxUseCase).listAgents(COMPANY_ID);
    }

    private org.springframework.test.web.servlet.ResultActions bulk(String action) throws Exception {
        return mockMvc.perform(post("/api/v1/omnichannel/inbox/bulk").contentType("application/json")
                .content("{\"conversationIds\":[\"" + UUID.randomUUID() + "\"],\"action\":\"" + action + "\"}"));
    }

    @Test
    void bulk_exigeAPermissaoDeCadaAcao() throws Exception {
        login(List.of("omnichannel:send"));
        bulk("UNREAD").andExpect(status().isOk());
        bulk("RESOLVE").andExpect(status().isForbidden());
        bulk("UNASSIGN").andExpect(status().isForbidden());

        login(List.of("omnichannel:update"));
        bulk("RESOLVE").andExpect(status().isOk());
    }

    @Test
    void buscaEmTodasAsConversas_respeitaQuemNaoVeTodas() throws Exception {
        login(List.of("omnichannel:read"));
        mockMvc.perform(get("/api/v1/omnichannel/inbox/messages/search").param("q", "laudo")
                .param("from", "2026-12-01")).andExpect(status().isOk());

        verify(inboxUseCase).searchAllMessages(COMPANY_ID, USER_ID,
                new com.becommerce.crm.communication.omnichannel.application.dto.InboxMessageQuery("laudo",
                        java.time.LocalDate.of(2026, 12, 1), null, null, null, null, false), 0, 30);
    }
}
