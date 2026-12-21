package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.masterdata.contact.registration.application.dto.RegistrationLinkResponse;
import com.becommerce.crm.masterdata.contact.registration.application.service.RegistrationLinkService;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RegistrationLinkToolProviderTest {

    private final RegistrationLinkService service = mock(RegistrationLinkService.class);
    private final RegistrationLinkToolProvider provider = new RegistrationLinkToolProvider(service);
    private final AgentConfig agent = mock(AgentConfig.class);
    private final UUID companyId = UUID.randomUUID();
    private final UUID contactId = UUID.randomUUID();

    private final UUID conversationId = UUID.randomUUID();

    private AgentToolSession session(UUID contact) {
        return new AgentToolSession(companyId, UUID.randomUUID(), conversationId, contact,
                "5511999999999", "Maria", UUID.randomUUID());
    }

    private AgentToolSession sessionWithoutConversation() {
        return new AgentToolSession(companyId, UUID.randomUUID(), null, contactId,
                "5511999999999", "Maria", UUID.randomUUID());
    }

    private void link(String url) {
        when(service.create(companyId, contactId, null)).thenReturn(new RegistrationLinkResponse(url, LocalDateTime.now()));
    }

    private static AiProvider.ToolCall call() {
        return new AiProvider.ToolCall("c1", RegistrationLinkToolProvider.SEND_LINK, Map.of());
    }

    @Test
    void disponivelSomenteComContato() {
        assertTrue(provider.isAvailable(agent, session(contactId)));
        assertFalse(provider.isAvailable(agent, session(null)));
    }

    @Test
    void expoeFerramentaEGuidance() {
        assertTrue(provider.handles("enviar_link_cadastro"));
        assertTrue(provider.guidance(agent, session(contactId)).orElseThrow().contains("não peça CPF"));
    }

    @Test
    void geraLinkComEscopoDaSessaoESemAtor() {
        link("https://app/cadastro/abc");

        String result = provider.execute(sessionWithoutConversation(), call());

        assertEquals("Link de cadastro: https://app/cadastro/abc (válido por 7 dias). Envie ao paciente.", result);
        verify(service).create(companyId, contactId, null);
    }

    @Test
    void naConversaOModeloRecebeOMarcadorENaoOEndereco() {
        link("https://app/cadastro/Ab__c_d-9");

        String result = provider.execute(session(contactId), call());

        assertTrue(result.contains(RegistrationLinkToolProvider.PLACEHOLDER));
        assertFalse(result.contains("https://app/cadastro/"));
        assertEquals("Preencha aqui: https://app/cadastro/Ab__c_d-9",
                provider.applyPendingLink(conversationId, "Preencha aqui: {{LINK_CADASTRO}}"));
    }

    @Test
    void linkCopiadoErradoETrocadoPeloCerto() {
        link("https://app/cadastro/TOKEN_certo-123");
        provider.execute(session(contactId), call());

        assertEquals("Link: https://app/cadastro/TOKEN_certo-123 (7 dias)",
                provider.applyPendingLink(conversationId, "Link: https://app/cadastro/TOKENcerto (7 dias)"));
    }

    @Test
    void semMarcadorOLinkVaiNoFimEUmaVezSo() {
        link("https://app/cadastro/xyz");
        provider.execute(session(contactId), call());

        assertEquals("Vou te mandar o link.\n\nLink de cadastro: https://app/cadastro/xyz",
                provider.applyPendingLink(conversationId, "Vou te mandar o link."));
        assertEquals("Outra resposta", provider.applyPendingLink(conversationId, "Outra resposta"));
    }

    @Test
    void semLinkPendenteNadaMuda() {
        assertEquals("Oi", provider.applyPendingLink(conversationId, "Oi"));
        assertEquals("Oi", provider.applyPendingLink(null, "Oi"));
    }

    @Test
    void falhaDevolveMensagemSegura() {
        when(service.create(any(), any(), isNull())).thenThrow(new IllegalStateException("boom"));

        String result = provider.execute(session(contactId), call());

        assertTrue(result.startsWith("Não foi possível gerar o link"));
    }

    @Test
    void segundaChamadaReenviaOMesmoLinkSemInvalidarOAnterior() {
        link("https://app/cadastro/primeiro");

        provider.execute(session(contactId), call());
        provider.applyPendingLink(conversationId, "{{LINK_CADASTRO}}");
        provider.execute(session(contactId), call());

        assertEquals("https://app/cadastro/primeiro", provider.applyPendingLink(conversationId, "{{LINK_CADASTRO}}"));
        verify(service, org.mockito.Mockito.times(1)).create(companyId, contactId, null);
    }

    @Test
    void orientacaoNaoExigeCadastroParaAtender() {
        String guidance = provider.guidance(agent, session(contactId)).orElseThrow();
        assertTrue(guidance.contains("Cadastro nunca é condição para atender"));
    }
}
