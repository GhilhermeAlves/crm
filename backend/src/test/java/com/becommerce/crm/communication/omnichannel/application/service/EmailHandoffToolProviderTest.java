package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.email.AiEmailService;
import com.becommerce.crm.automation.ai.application.email.EmailDraft;
import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.automation.ai.domain.AgentProfile;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationNoteRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.sales.activity.application.port.in.ActivityUseCase;
import com.becommerce.crm.sales.pipeline.application.port.in.OpportunityUseCase;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmailHandoffToolProviderTest {

    private final AgentProfileRepository profiles = mock(AgentProfileRepository.class);
    private final AiEmailService email = mock(AiEmailService.class);
    private final OmnichannelConversationRepository conversations = mock(OmnichannelConversationRepository.class);
    private final OpportunityUseCase opportunities = mock(OpportunityUseCase.class);
    private final ActivityUseCase activities = mock(ActivityUseCase.class);
    private final ConversationNoteRepository notes = mock(ConversationNoteRepository.class);
    private final EmailHandoffToolProvider provider = new EmailHandoffToolProvider(profiles, email, conversations,
            opportunities, activities, notes);

    private final UUID companyId = UUID.randomUUID();
    private final UUID conversationId = UUID.randomUUID();
    private final UUID contactId = UUID.randomUUID();

    private AgentProfile profile(String category, boolean active) {
        return new AgentProfile(UUID.randomUUID(), companyId, "Eva · E-mail", null, null, null, null, null, null,
                null, category, null, null, null, false, null, null, active, false, null, null);
    }

    private AgentToolSession session() {
        return new AgentToolSession(companyId, UUID.randomUUID(), conversationId, contactId, "5534999998888",
                "Raquel", UUID.randomUUID());
    }

    private String run(Map<String, Object> args) {
        when(conversations.findById(conversationId)).thenReturn(Optional.empty());
        return provider.execute(session(), new AiProvider.ToolCall("c1", EmailHandoffToolProvider.SEND, args));
    }

    @Test
    void soAparecePassandoAgenteDeEmailLigado() {
        when(profiles.findAll(companyId)).thenReturn(List.of(profile("AGENDA", true), profile("EMAIL", false)));
        assertFalse(provider.isAvailable(mock(AgentConfig.class), session()));

        when(profiles.findAll(companyId)).thenReturn(List.of(profile("EMAIL", true)));
        assertTrue(provider.isAvailable(mock(AgentConfig.class), session()));
    }

    @Test
    void agenteDeEmailEscreveEEnviaComOConteudoCombinado() {
        AgentProfile eva = profile("EMAIL", true);
        when(profiles.findAll(companyId)).thenReturn(List.of(eva));
        when(email.blockedReason(companyId, contactId)).thenReturn(Optional.empty());
        EmailDraft draft = new EmailDraft("Seu orçamento", "Total R$ 159,80");
        when(email.draft(eq(companyId), eq(eva.id()), any(), eq(contactId), any(), any())).thenReturn(draft);

        String result = run(Map.of("conteudo", "2 bonecos 9 cm R$ 99,80; 4 animais R$ 60,00; total R$ 159,80"));

        assertTrue(result.contains("E-mail enviado por Eva"));
        verify(email).draft(eq(companyId), eq(eva.id()), argThat(o -> o.contains("total R$ 159,80")),
                eq(contactId), any(), any());
        verify(email).send(companyId, contactId, draft);
        verify(notes).add(eq(companyId), eq(conversationId), argThat(n -> n.body().contains("Seu orçamento")));
    }

    @Test
    void semEmailNoCadastroPedeOEmail() {
        when(profiles.findAll(companyId)).thenReturn(List.of(profile("EMAIL", true)));
        when(email.blockedReason(companyId, contactId)).thenReturn(Optional.of("Contato sem e-mail."));

        String result = run(Map.of("conteudo", "orçamento"));

        assertTrue(result.contains("atualizar_cadastro"));
        verify(email, never()).send(any(), any(), any());
    }

    @Test
    void primeiroNomeDoAgente() {
        assertEquals("Eva", EmailHandoffToolProvider.firstName("Eva · E-mail"));
        assertEquals("Ana", EmailHandoffToolProvider.firstName("Ana - Recepção"));
    }
}
