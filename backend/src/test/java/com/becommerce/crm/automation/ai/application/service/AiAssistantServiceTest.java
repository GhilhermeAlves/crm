package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.context.AiApplicationContext;
import com.becommerce.crm.automation.ai.application.context.AiCompanyContext;
import com.becommerce.crm.automation.ai.application.context.AiPermissionContext;
import com.becommerce.crm.automation.ai.application.context.AiUserContext;
import com.becommerce.crm.automation.ai.application.context.ResolvedAiContext;
import com.becommerce.crm.automation.ai.application.dto.AiActionResponse;
import com.becommerce.crm.automation.ai.application.dto.AiChatRequest;
import com.becommerce.crm.automation.ai.application.dto.AiContextPayload;
import com.becommerce.crm.automation.ai.application.port.output.AiChatRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.application.port.output.AiUsageLedgerRepository;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository;
import com.becommerce.crm.automation.ai.application.tool.AiToolRegistry;
import com.becommerce.crm.automation.ai.application.tool.AiToolResult;
import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.automation.ai.domain.AiConversation;
import com.becommerce.crm.automation.ai.domain.AiConversationNotFoundException;
import com.becommerce.crm.automation.ai.domain.AiMessage;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiAssistantServiceTest {

    @Mock AiChatRepository chatRepository;
    @Mock AiProvider aiProvider;
    @Mock AiContextResolver contextResolver;
    @Mock AiToolRegistry toolRegistry;
    @Mock TenantAuditRecorder auditor;
    @Mock AiUsageLedgerRepository ledger;
    @Mock AssistantStoreRepository assistantStore;

    @InjectMocks AiAssistantService aiAssistantService;

    private final UUID companyId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final List<String> permissions = List.of("contact:read", "opportunity:read");

    @AfterEach
    void clearContext() {
        TenantContext.clear();
    }

    private ResolvedAiContext resolved(String crmContext) {
        return new ResolvedAiContext(
                new AiUserContext(userId),
                new AiCompanyContext(companyId),
                new AiPermissionContext(permissions),
                new AiApplicationContext("CUSTOMER", "customer", "/contacts/abc"),
                null,
                crmContext);
    }

    @Test
    void shouldCreateConversationAndReturnProviderAnswer() {
        when(aiProvider.chatWithTools(any())).thenReturn(AiProvider.ChatResult.content("Resposta do assistente."));
        when(aiProvider.providerName()).thenReturn("FAKE");
        when(contextResolver.resolve(eq(companyId), eq(userId), eq(permissions), any()))
                .thenReturn(resolved("Cliente: João"));
        when(chatRepository.saveConversation(any())).thenAnswer(inv -> inv.getArgument(0));
        when(chatRepository.findMessagesByConversation(any())).thenReturn(List.of());

        var request = new AiChatRequest("Como está esse cliente?", null,
                new AiContextPayload("customer360", UUID.randomUUID()));

        var response = aiAssistantService.chat(companyId, userId, permissions, request);

        assertNotNull(response.conversationId());
        assertEquals("Resposta do assistente.", response.message());
        assertEquals("FAKE", response.provider());

        ArgumentCaptor<AiConversation> convCaptor = ArgumentCaptor.forClass(AiConversation.class);
        verify(chatRepository, atLeastOnce()).saveConversation(convCaptor.capture());
        assertEquals(companyId, convCaptor.getValue().getCompanyId());
        assertEquals(userId, convCaptor.getValue().getUserId());

        ArgumentCaptor<AiMessage> msgCaptor = ArgumentCaptor.forClass(AiMessage.class);
        verify(chatRepository, times(2)).saveMessage(msgCaptor.capture());
        assertEquals("user", msgCaptor.getAllValues().get(0).getRole());
        assertEquals("assistant", msgCaptor.getAllValues().get(1).getRole());
        assertEquals(companyId, msgCaptor.getAllValues().get(0).getCompanyId());

        verify(auditor).record(eq(companyId), any(), any(), eq("AiConversation"),
                any(), any(), eq(userId), any());
        assertNull(TenantContext.getCompanyId(), "contexto deve ser limpo");
    }

    @Test
    void savesCostSourcesAndUnansweredWithoutShowingTheMark() {
        when(aiProvider.chatWithTools(any()))
                .thenReturn(AiProvider.ChatResult.withToolCalls(List.of(
                        new AiProvider.ToolCall("1", "summarize_team_tasks", Map.of()))))
                .thenReturn(AiProvider.ChatResult.content("Não tenho esse dado. [[SEM_RESPOSTA]]"));
        when(aiProvider.providerName()).thenReturn("FAKE");
        when(toolRegistry.execute(eq("summarize_team_tasks"), any(), any()))
                .thenReturn(AiToolResult.ok("summarize_team_tasks", "ok"));
        when(contextResolver.resolve(any(), any(), any(), any())).thenReturn(resolved(null));
        when(chatRepository.saveConversation(any())).thenAnswer(inv -> inv.getArgument(0));
        when(ledger.sumCostBrlByRef(eq(companyId), any(), any())).thenReturn(new BigDecimal("0.0787"));
        when(assistantStore.searchKnowledge(eq(companyId), any(), anyInt())).thenReturn(
                List.of(new AssistantStoreRepository.KnowledgeEntry("Tem estacionamento?", "Sim, gratuito.")));

        var response = aiAssistantService.chat(companyId, userId, permissions,
                new AiChatRequest("Quem tem mais tarefas?", null, null));

        assertEquals("Não tenho esse dado.", response.message());
        assertEquals(new BigDecimal("0.0787"), response.reply().costBrl());
        assertEquals(List.of("TASK_COUNT"), response.reply().sources());
        assertTrue(response.reply().unanswered());

        ArgumentCaptor<AiProvider.ChatRequest> sent = ArgumentCaptor.forClass(AiProvider.ChatRequest.class);
        verify(aiProvider, times(2)).chatWithTools(sent.capture());
        assertTrue(sent.getAllValues().get(0).messages().stream()
                .anyMatch(m -> m.content() != null && m.content().contains("Sim, gratuito.")));
    }

    @Test
    void shouldRejectConversationFromAnotherUser() {
        UUID otherUserId = UUID.randomUUID();
        AiConversation foreign = AiConversation.reconstitute(UUID.randomUUID(), companyId, otherUserId,
                "customer360", UUID.randomUUID(), "titulo", LocalDateTime.now(), LocalDateTime.now());
        when(chatRepository.findConversationById(foreign.getId())).thenReturn(Optional.of(foreign));

        var request = new AiChatRequest("oi", foreign.getId(), null);

        assertThrows(AiConversationNotFoundException.class,
                () -> aiAssistantService.chat(companyId, userId, permissions, request));
        verify(aiProvider, never()).chatWithTools(any());
    }

    @Test
    void shouldRejectConversationFromAnotherCompany() {
        UUID otherCompany = UUID.randomUUID();
        AiConversation foreign = AiConversation.reconstitute(UUID.randomUUID(), otherCompany, userId,
                "customer360", UUID.randomUUID(), "titulo", LocalDateTime.now(), LocalDateTime.now());
        when(chatRepository.findConversationById(foreign.getId())).thenReturn(Optional.of(foreign));

        var request = new AiChatRequest("oi", foreign.getId(), null);

        assertThrows(AiConversationNotFoundException.class,
                () -> aiAssistantService.chat(companyId, userId, permissions, request));
        verify(aiProvider, never()).chatWithTools(any());
    }

    @Test
    void shouldRejectMissingConversation() {
        UUID id = UUID.randomUUID();
        when(chatRepository.findConversationById(id)).thenReturn(Optional.empty());

        var request = new AiChatRequest("oi", id, null);

        assertThrows(AiConversationNotFoundException.class,
                () -> aiAssistantService.chat(companyId, userId, permissions, request));
        verify(aiProvider, never()).chatWithTools(any());
    }

    @Test
    void shouldIncludeResolvedContextInPrompt() {
        when(contextResolver.resolve(eq(companyId), eq(userId), eq(permissions), any()))
                .thenReturn(resolved("Cliente: João\nOportunidades abertas: 2"));
        when(chatRepository.saveConversation(any())).thenAnswer(inv -> inv.getArgument(0));
        when(chatRepository.findMessagesByConversation(any())).thenReturn(List.of());
        when(aiProvider.chatWithTools(any())).thenReturn(AiProvider.ChatResult.content("ok"));
        when(aiProvider.providerName()).thenReturn("FAKE");

        var request = new AiChatRequest("Como está?", null, new AiContextPayload("customer", UUID.randomUUID()));

        aiAssistantService.chat(companyId, userId, permissions, request);

        ArgumentCaptor<AiProvider.ChatRequest> captor = ArgumentCaptor.forClass(AiProvider.ChatRequest.class);
        verify(aiProvider).chatWithTools(captor.capture());
        assertTrue(captor.getValue().messages().stream()
                .anyMatch(m -> "system".equals(m.role()) && m.content().contains("João")),
                "contexto resolvido deve entrar no prompt");
        assertEquals(companyId, captor.getValue().companyId());
        assertEquals(userId, captor.getValue().userId());
    }

    @Test
    void shouldNotAddContextWhenResolveReturnsNull() {
        when(contextResolver.resolve(eq(companyId), eq(userId), eq(permissions), any()))
                .thenReturn(resolved(null));
        when(chatRepository.saveConversation(any())).thenAnswer(inv -> inv.getArgument(0));
        when(chatRepository.findMessagesByConversation(any())).thenReturn(List.of());
        when(aiProvider.chatWithTools(any())).thenReturn(AiProvider.ChatResult.content("ok"));
        when(aiProvider.providerName()).thenReturn("FAKE");

        var request = new AiChatRequest("Quais oportunidades estão paradas?", null,
                new AiContextPayload("pipeline", null));

        aiAssistantService.chat(companyId, userId, permissions, request);

        ArgumentCaptor<AiProvider.ChatRequest> captor = ArgumentCaptor.forClass(AiProvider.ChatRequest.class);
        verify(aiProvider).chatWithTools(captor.capture());
        assertTrue(captor.getValue().messages().stream()
                .noneMatch(m -> "system".equals(m.role()) && !m.content().startsWith("Você é o Léo")),
                "nenhum contexto de registro deve ser injetado quando não há registro em foco");
    }

    @Test
    void shouldExecuteToolCallAndReturnFinalAnswer() {
        // 1ª chamada: modelo solicita get_opportunity.
        // 2ª chamada: modelo recebe o resultado e responde o texto final.
        when(aiProvider.chatWithTools(any()))
                .thenReturn(AiProvider.ChatResult.withToolCalls(List.of(
                        new AiProvider.ToolCall("call_1", "get_opportunity", Map.of("opportunityId", "abc")))))
                .thenReturn(AiProvider.ChatResult.content("O cliente desta oportunidade é João Silva."));
        when(aiProvider.providerName()).thenReturn("FAKE");

        AiToolResult toolResult = AiToolResult.ok("get_opportunity",
                Map.of("title", "Proposta A", "contactId", "xyz"));
        when(toolRegistry.execute(eq("get_opportunity"), any(), any())).thenReturn(toolResult);

        when(contextResolver.resolve(eq(companyId), eq(userId), eq(permissions), any()))
                .thenReturn(resolved(null));
        when(chatRepository.saveConversation(any())).thenAnswer(inv -> inv.getArgument(0));
        when(chatRepository.findMessagesByConversation(any())).thenReturn(List.of());

        var request = new AiChatRequest("Qual é o cliente desta oportunidade?", null,
                new AiContextPayload("opportunity", "/opportunities/x", "OPPORTUNITY", UUID.randomUUID()));

        var response = aiAssistantService.chat(companyId, userId, permissions, request);

        assertEquals("O cliente desta oportunidade é João Silva.", response.message());

        // A Tool foi executada pelo backend (via registry), não pelo modelo.
        ArgumentCaptor<AiProvider.ChatRequest> captor = ArgumentCaptor.forClass(AiProvider.ChatRequest.class);
        verify(aiProvider, times(2)).chatWithTools(captor.capture());
        verify(toolRegistry).execute(eq("get_opportunity"), any(), any());

        // A auditoria registra a Tool call.
        verify(auditor, atLeastOnce()).record(eq(companyId), any(), any(), eq("AiTool"),
                eq("get_opportunity"), any(), eq(userId), any());
        assertNull(TenantContext.getCompanyId(), "contexto deve ser limpo");
    }

@Test
    void shouldAuditToolFailureWhenPermissionDenied() {
        when(aiProvider.chatWithTools(any()))
                .thenReturn(AiProvider.ChatResult.withToolCalls(List.of(
                        new AiProvider.ToolCall("call_1", "get_opportunity", Map.of("opportunityId", "abc")))))
                .thenReturn(AiProvider.ChatResult.content("Sem acesso a oportunidades."));
        when(aiProvider.providerName()).thenReturn("FAKE");

        AiToolResult denied = AiToolResult.fail("get_opportunity", "Sem permissão de leitura");
        when(toolRegistry.execute(eq("get_opportunity"), any(), any())).thenReturn(denied);

        when(contextResolver.resolve(eq(companyId), eq(userId), eq(permissions), any()))
                .thenReturn(resolved(null));
        when(chatRepository.saveConversation(any())).thenAnswer(inv -> inv.getArgument(0));
        when(chatRepository.findMessagesByConversation(any())).thenReturn(List.of());

        var request = new AiChatRequest("Quais oportunidades estão abertas?", null, null);

        var response = aiAssistantService.chat(companyId, userId, permissions, request);
        assertEquals("Sem acesso a oportunidades.", response.message());
        verify(auditor, atLeastOnce()).record(eq(companyId), any(), any(), eq("AiTool"),
                eq("get_opportunity"), any(), eq(userId), any());
    }

    @Test
    void shouldListConversationsScopedToUser() {
        AiConversation c1 = AiConversation.reconstitute(UUID.randomUUID(), companyId, userId,
                "customer360", UUID.randomUUID(), "Como está o cliente?",
                LocalDateTime.now(), LocalDateTime.now());
        AiConversation c2 = AiConversation.reconstitute(UUID.randomUUID(), companyId, userId,
                "opportunity", UUID.randomUUID(), "Quem é o cliente?",
                LocalDateTime.now(), LocalDateTime.now());
        when(chatRepository.findConversationsByUser(companyId, userId)).thenReturn(List.of(c1, c2));

        var result = aiAssistantService.listConversations(companyId, userId);

        assertEquals(2, result.size());
        assertEquals(c1.getId(), result.get(0).id());
        assertEquals("Como está o cliente?", result.get(0).title());
        verify(chatRepository).findConversationsByUser(companyId, userId);
        assertNull(TenantContext.getCompanyId(), "contexto deve ser limpo");
    }

    @Test
    void shouldListMessagesOfOwnedConversationInOrder() {
        UUID conversationId = UUID.randomUUID();
        AiConversation owned = AiConversation.reconstitute(conversationId, companyId, userId,
                "customer360", UUID.randomUUID(), "titulo", LocalDateTime.now(), LocalDateTime.now());
        AiMessage userMsg = AiMessage.reconstitute(UUID.randomUUID(), companyId, conversationId,
                "user", "Como está esse cliente?", LocalDateTime.now());
        AiMessage assistantMsg = AiMessage.reconstitute(UUID.randomUUID(), companyId, conversationId,
                "assistant", "O cliente está ativo.", LocalDateTime.now());
        AiMessage toolMsg = AiMessage.reconstitute(UUID.randomUUID(), companyId, conversationId,
                "tool", "{\"success\":true}", LocalDateTime.now());
        when(chatRepository.findConversationById(conversationId)).thenReturn(Optional.of(owned));
        when(chatRepository.findMessagesByConversation(conversationId))
                .thenReturn(List.of(userMsg, toolMsg, assistantMsg));

        var result = aiAssistantService.getConversationMessages(companyId, userId, conversationId);

        // mensagens "system"/"tool" internas não são expostas ao frontend
        assertEquals(2, result.size());
        assertEquals("user", result.get(0).role());
        assertEquals("assistant", result.get(1).role());
        assertNull(TenantContext.getCompanyId(), "contexto deve ser limpo");
    }

    @Test
    void shouldRejectMessagesOfForeignConversation() {
        UUID conversationId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        AiConversation foreign = AiConversation.reconstitute(conversationId, companyId, otherUserId,
                "customer360", UUID.randomUUID(), "titulo", LocalDateTime.now(), LocalDateTime.now());
        when(chatRepository.findConversationById(conversationId)).thenReturn(Optional.of(foreign));

        assertThrows(AiConversationNotFoundException.class,
                () -> aiAssistantService.getConversationMessages(companyId, userId, conversationId));
        verify(chatRepository, never()).findMessagesByConversation(any());
        assertNull(TenantContext.getCompanyId(), "contexto deve ser limpo");
    }

    @Test
    void shouldRejectMessagesOfForeignCompany() {
        UUID conversationId = UUID.randomUUID();
        UUID otherCompany = UUID.randomUUID();
        AiConversation foreign = AiConversation.reconstitute(conversationId, otherCompany, userId,
                "customer360", UUID.randomUUID(), "titulo", LocalDateTime.now(), LocalDateTime.now());
        when(chatRepository.findConversationById(conversationId)).thenReturn(Optional.of(foreign));

        assertThrows(AiConversationNotFoundException.class,
                () -> aiAssistantService.getConversationMessages(companyId, userId, conversationId));
        verify(chatRepository, never()).findMessagesByConversation(any());
        assertNull(TenantContext.getCompanyId(), "contexto deve ser limpo");
    }

    @Test
    void shouldRejectMessagesOfMissingConversation() {
        UUID conversationId = UUID.randomUUID();
        when(chatRepository.findConversationById(conversationId)).thenReturn(Optional.empty());

        assertThrows(AiConversationNotFoundException.class,
                () -> aiAssistantService.getConversationMessages(companyId, userId, conversationId));
        verify(chatRepository, never()).findMessagesByConversation(any());
        assertNull(TenantContext.getCompanyId(), "contexto deve ser limpo");
    }

    @Test
    void systemPromptHasCurrentDateScreenAndConfirmationRule() {
        aiAssistantService.setClock(java.time.Clock.fixed(
                java.time.Instant.parse("2026-10-12T12:30:00Z"), java.time.ZoneOffset.UTC));

        String prompt = aiAssistantService.systemPrompt(AiApplicationContext.of("agenda", "/agenda"));

        assertTrue(prompt.startsWith("Você é o Léo"));
        assertTrue(prompt.contains("12/10/2026 09:30 (horário de Brasília)"), prompt);
        assertTrue(prompt.contains("O usuário está na tela: Agenda (/agenda)."));
        assertTrue(prompt.contains("PROPOSTA que o usuário confirma"));
        assertTrue(prompt.contains(
                "lançar receitas/despesas, dar baixa em lançamentos e registrar movimentações de estoque"));
        assertTrue(prompt.contains("- Controle financeiro — /finance/control: "));
    }

    @Test
    void systemPromptWithoutKnownScreenOmitsCurrentScreen() {
        String prompt = aiAssistantService.systemPrompt(null);

        assertFalse(prompt.contains("O usuário está na tela"));
    }

    private void stubNewConversation() {
        when(aiProvider.providerName()).thenReturn("FAKE");
        when(contextResolver.resolve(eq(companyId), eq(userId), eq(permissions), any()))
                .thenReturn(resolved(null));
        when(chatRepository.saveConversation(any())).thenAnswer(inv -> inv.getArgument(0));
        when(chatRepository.findMessagesByConversation(any())).thenReturn(List.of());
    }

    private AiActionResponse proposal(String description) {
        return new AiActionResponse(UUID.randomUUID(), UUID.randomUUID(), "create_task", "Task", null,
                description, "PROPOSED", Map.of(), null, null, LocalDateTime.now(), LocalDateTime.now());
    }

    @Test
    void shouldMakeFinalCallWithoutToolsWhenIterationLimitIsHit() {
        AiProvider.ChatResult loopForever = AiProvider.ChatResult.withToolCalls(List.of(
                new AiProvider.ToolCall("call_1", "get_opportunity", Map.of("opportunityId", "abc"))));
        when(aiProvider.chatWithTools(any())).thenAnswer(inv -> {
            AiProvider.ChatRequest req = inv.getArgument(0);
            return req.tools().isEmpty() ? AiProvider.ChatResult.content("Resumo: consultei a oportunidade.")
                    : loopForever;
        });
        when(toolRegistry.toolDefinitions()).thenReturn(List.of(
                new AiProvider.ToolDefinition("get_opportunity", "d", Map.of())));
        when(toolRegistry.execute(eq("get_opportunity"), any(), any()))
                .thenReturn(AiToolResult.ok("get_opportunity", Map.of("title", "A")));
        stubNewConversation();

        var response = aiAssistantService.chat(companyId, userId, permissions,
                new AiChatRequest("faça tudo", null, null));

        assertEquals("Resumo: consultei a oportunidade.", response.message());
        ArgumentCaptor<AiProvider.ChatRequest> captor = ArgumentCaptor.forClass(AiProvider.ChatRequest.class);
        // 1 inicial + 8 iterações + 1 chamada final sem ferramentas
        verify(aiProvider, times(10)).chatWithTools(captor.capture());
        AiProvider.ChatRequest last = captor.getAllValues().get(9);
        assertTrue(last.tools().isEmpty());
        assertEquals(AiAssistantService.FINAL_SUMMARY_INSTRUCTION,
                last.messages().get(last.messages().size() - 1).content());
        verify(toolRegistry, times(8)).execute(eq("get_opportunity"), any(), any());
    }

    @Test
    void shouldBuildAnswerFromProposalsWhenFinalContentIsEmpty() {
        AiActionResponse p1 = proposal("Criar tarefa: ligar para João");
        AiActionResponse p2 = proposal("Criar tarefa: enviar orçamento");
        when(aiProvider.chatWithTools(any()))
                .thenReturn(AiProvider.ChatResult.withToolCalls(List.of(
                        new AiProvider.ToolCall("c1", "create_task", Map.of("title", "ligar")),
                        new AiProvider.ToolCall("c2", "create_task", Map.of("title", "orçamento")))))
                .thenReturn(AiProvider.ChatResult.content(null));
        when(toolRegistry.execute(eq("create_task"), any(), eq(Map.of("title", "ligar"))))
                .thenReturn(AiToolResult.ok("create_task", p1));
        when(toolRegistry.execute(eq("create_task"), any(), eq(Map.of("title", "orçamento"))))
                .thenReturn(AiToolResult.ok("create_task", p2));
        stubNewConversation();

        var response = aiAssistantService.chat(companyId, userId, permissions,
                new AiChatRequest("crie as tarefas", null, null));

        assertEquals("Preparei 2 ações para você confirmar: Criar tarefa: ligar para João; "
                + "Criar tarefa: enviar orçamento.", response.message());
        assertEquals(2, response.actions().size());
    }

    @Test
    void shouldFallBackToFixedTextWithoutProposals() {
        assertEquals("Não consegui produzir uma resposta final.",
                AiAssistantService.fallbackFromProposals(List.of()));
    }

    @Test
    void shouldReuseExistingProposalForDuplicateToolCallInSameTurn() {
        AiActionResponse p = proposal("Criar tarefa: ligar para João");
        when(aiProvider.chatWithTools(any()))
                .thenReturn(AiProvider.ChatResult.withToolCalls(List.of(
                        new AiProvider.ToolCall("c1", "create_task", Map.of("title", "ligar", "due", "amanhã")))))
                .thenReturn(AiProvider.ChatResult.withToolCalls(List.of(
                        new AiProvider.ToolCall("c2", "create_task", Map.of("due", "amanhã", "title", "ligar")))))
                .thenReturn(AiProvider.ChatResult.content("Deixei pronto para confirmação."));
        when(toolRegistry.execute(eq("create_task"), any(), any())).thenReturn(AiToolResult.ok("create_task", p));
        stubNewConversation();

        var response = aiAssistantService.chat(companyId, userId, permissions,
                new AiChatRequest("crie a tarefa", null, null));

        verify(toolRegistry, times(1)).execute(eq("create_task"), any(), any());
        assertEquals(1, response.actions().size());
        assertEquals(p.id(), response.actions().get(0).id());
        ArgumentCaptor<AiProvider.ChatRequest> captor = ArgumentCaptor.forClass(AiProvider.ChatRequest.class);
        verify(aiProvider, times(3)).chatWithTools(captor.capture());
        // a segunda chamada recebe de volta a mesma proposta (mesmo id)
        var msgs = captor.getAllValues().get(2).messages();
        assertTrue(msgs.get(msgs.size() - 1).content().contains(p.id().toString()));
    }

    @Test
    void systemPromptShouldStateLimitsAndDependencies() {
        String prompt = aiAssistantService.systemPrompt(null);
        assertTrue(prompt.contains("isso eu ainda não consigo fazer"));
        assertTrue(prompt.contains("proponha primeiro o cadastro"));
    }
}
