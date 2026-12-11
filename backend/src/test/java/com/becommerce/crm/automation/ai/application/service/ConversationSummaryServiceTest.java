package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AiProviderException;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationStatus;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageDirection;
import com.becommerce.crm.communication.omnichannel.domain.MessageStatus;
import com.becommerce.crm.communication.omnichannel.domain.MessageType;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConversationSummaryServiceTest {

    private final UUID companyId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID conversationId = UUID.randomUUID();
    private final UUID channelId = UUID.randomUUID();
    private final OmnichannelConversationRepository conversations = mock(OmnichannelConversationRepository.class);
    private final OmnichannelMessageRepository messages = mock(OmnichannelMessageRepository.class);
    private final AiProvider provider = mock(AiProvider.class);
    private final ConversationSummaryService service = new ConversationSummaryService(conversations, messages,
            new AiChatFailover(List.of(provider)));

    private void conversationOf(UUID owner) {
        when(conversations.findById(conversationId)).thenReturn(Optional.of(Conversation.reconstitute(
                conversationId, owner, channelId, null, "5511999990000", ConversationStatus.OPEN,
                LocalDateTime.now(), 0, LocalDateTime.now(), LocalDateTime.now())));
    }

    private Message message(MessageDirection direction, String body) {
        return Message.reconstitute(UUID.randomUUID(), companyId, conversationId, channelId, direction,
                "5511999990000", "120000000", MessageType.TEXT, body, MessageStatus.SENT, null,
                UUID.randomUUID(), null, null, null, LocalDateTime.now(), LocalDateTime.now());
    }

    @Test
    void resumeAsMensagensComQuemFalou() {
        conversationOf(companyId);
        when(messages.findRecentByConversation(conversationId, ConversationSummaryService.HISTORY_LIMIT))
                .thenReturn(List.of(message(MessageDirection.INBOUND, "Quero marcar avaliação"),
                        message(MessageDirection.OUTBOUND, "Temos terça às 10h"),
                        message(MessageDirection.INBOUND, "  ")));
        when(provider.chatWithTools(any())).thenReturn(AiProvider.ChatResult.content(" - Quer avaliação "));

        var result = service.summarize(companyId, userId, conversationId);

        assertEquals("- Quer avaliação", result.summary());
        assertEquals(2, result.messageCount());
        ArgumentCaptor<AiProvider.ChatRequest> request = ArgumentCaptor.forClass(AiProvider.ChatRequest.class);
        verify(provider).chatWithTools(request.capture());
        String sent = request.getValue().messages().get(1).content();
        assertEquals("Cliente: Quero marcar avaliação\nAtendimento: Temos terça às 10h", sent);
    }

    @Test
    void semMensagens_naoChamaAIa() {
        conversationOf(companyId);
        when(messages.findRecentByConversation(conversationId, ConversationSummaryService.HISTORY_LIMIT))
                .thenReturn(List.of());

        var result = service.summarize(companyId, userId, conversationId);

        assertNull(result.summary());
        verify(provider, never()).chatWithTools(any());
    }

    @Test
    void conversaDeOutraEmpresa_naoExiste() {
        conversationOf(UUID.randomUUID());
        assertThrows(OmnichannelNotFoundException.class,
                () -> service.summarize(companyId, userId, conversationId));
        verify(provider, never()).chatWithTools(any());
    }

    @Test
    void respostaVazia_viraErroClaro() {
        conversationOf(companyId);
        when(messages.findRecentByConversation(conversationId, ConversationSummaryService.HISTORY_LIMIT))
                .thenReturn(List.of(message(MessageDirection.INBOUND, "Oi")));
        when(provider.chatWithTools(any())).thenReturn(AiProvider.ChatResult.content(" "));

        assertThrows(AiProviderException.class, () -> service.summarize(companyId, userId, conversationId));
    }

    @Test
    void mensagemLongaECortada() {
        String line = ConversationSummaryService.line(message(MessageDirection.INBOUND, "a".repeat(700)));
        assertTrue(line.endsWith("…"));
        assertEquals("Cliente: ".length() + ConversationSummaryService.MESSAGE_MAX_CHARS + 1, line.length());
    }
}
