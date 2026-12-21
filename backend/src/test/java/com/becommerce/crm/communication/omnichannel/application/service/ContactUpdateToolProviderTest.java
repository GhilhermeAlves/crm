package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.masterdata.contact.application.dto.request.UpdateContactRequest;
import com.becommerce.crm.masterdata.contact.application.port.in.ContactUseCase;
import com.becommerce.crm.masterdata.contact.application.port.out.ContactRepository;
import com.becommerce.crm.masterdata.contact.domain.exception.ContactConflictException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ContactUpdateToolProviderTest {

    private final OmnichannelConversationRepository conversations = mock(OmnichannelConversationRepository.class);
    private final OmnichannelChannelRepository channels = mock(OmnichannelChannelRepository.class);
    private final ContactUseCase contactUseCase = mock(ContactUseCase.class);
    private final ContactUpdateToolProvider provider = new ContactUpdateToolProvider(conversations, channels,
            new ConversationContactResolver(mock(ContactRepository.class), contactUseCase), contactUseCase);

    private final UUID companyId = UUID.randomUUID();
    private final UUID contactId = UUID.randomUUID();
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        Channel channel = Channel.create(companyId, ChannelType.WHATSAPP, ChannelProvider.EVOLUTION, "Canal", "ext",
                null, null);
        conversation = Conversation.create(companyId, channel.getId(), contactId, "5534999998888");
        when(conversations.findById(conversation.getId())).thenReturn(Optional.of(conversation));
        when(channels.findById(channel.getId())).thenReturn(Optional.of(channel));
    }

    private AgentToolSession session(UUID conversationId) {
        return new AgentToolSession(companyId, UUID.randomUUID(), conversationId, contactId,
                conversation.getExternalPhone(), "Raquel", UUID.randomUUID());
    }

    private String run(Map<String, Object> args) {
        return provider.execute(session(conversation.getId()),
                new AiProvider.ToolCall("c1", ContactUpdateToolProvider.UPDATE, args));
    }

    private UpdateContactRequest captured() {
        ArgumentCaptor<UpdateContactRequest> request = ArgumentCaptor.forClass(UpdateContactRequest.class);
        verify(contactUseCase).updateFromRegistrationLink(eq(companyId), eq(contactId), request.capture());
        return request.getValue();
    }

    @Test
    void soExisteDentroDeUmaConversa() {
        assertTrue(provider.isAvailable(mock(AgentConfig.class), session(conversation.getId())));
        assertFalse(provider.isAvailable(mock(AgentConfig.class), session(null)));
    }

    @Test
    void gravaEmailENomeNoContatoDaConversa() {
        String result = run(Map.of("email", " Raquel.Alves@Gmail.com ", "nome", "Raquel", "sobrenome", "Alves"));

        assertTrue(result.startsWith("Cadastro atualizado"));
        UpdateContactRequest request = captured();
        assertEquals("raquel.alves@gmail.com", request.email());
        assertEquals("Raquel", request.firstName());
        assertEquals("Alves", request.lastName());
        assertNull(request.phone());
        assertNull(request.cpf());
    }

    @Test
    void gravaEnderecoEDataDeNascimento() {
        run(Map.of("data_nascimento", "05/03/1990", "rua", "Rua A", "numero", "10", "cidade", "Uberlândia",
                "uf", "mg"));

        UpdateContactRequest request = captured();
        assertEquals(LocalDate.of(1990, 3, 5), request.birthDate());
        assertEquals("Rua A", request.street());
        assertEquals("MG", request.state());
    }

    @Test
    void emailInvalidoNaoChamaOServicoEPedeParaConferir() {
        String result = run(Map.of("email", "raquel@gmail"));

        assertTrue(result.contains("inválido"));
        verify(contactUseCase, never()).updateFromRegistrationLink(any(), any(), any());
    }

    @Test
    void emailInvalidoNaoImpedeOsOutrosCampos() {
        String result = run(Map.of("email", "raquel gmail.com", "nome", "Raquel"));

        assertTrue(result.contains("Não gravado"));
        UpdateContactRequest request = captured();
        assertNull(request.email());
        assertEquals("Raquel", request.firstName());
    }

    @Test
    void emailDeOutraPessoaDevolveAviso() {
        when(contactUseCase.updateFromRegistrationLink(eq(companyId), eq(contactId), any()))
                .thenThrow(new ContactConflictException("Já existe um contato com este e-mail."));

        String result = run(Map.of("email", "outra@empresa.com"));

        assertTrue(result.contains("outra pessoa"));
    }

    @Test
    void semDadosNaoChamaOServico() {
        String result = run(Map.of());

        assertTrue(result.contains("ao menos um dado"));
        verify(contactUseCase, never()).updateFromRegistrationLink(any(), any(), any());
    }

    @Test
    void validaDataEUf() {
        List<String> problems = new ArrayList<>();
        assertNull(ContactUpdateToolProvider.birthDate("31/02/1990", problems));
        assertNull(ContactUpdateToolProvider.birthDate("01/01/2999", problems));
        assertNull(ContactUpdateToolProvider.state("Minas", problems));
        assertEquals(3, problems.size());
        assertEquals(LocalDate.of(1990, 3, 5), ContactUpdateToolProvider.birthDate("1990-03-05", problems));
    }
}
