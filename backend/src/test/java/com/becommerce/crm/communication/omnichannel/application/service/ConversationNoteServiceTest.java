package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationNoteResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationNoteRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationNoteRepository.Note;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConversationNoteServiceTest {

    private final ConversationNoteRepository notes = mock(ConversationNoteRepository.class);
    private final OmnichannelConversationRepository conversations = mock(OmnichannelConversationRepository.class);
    private final ConversationNoteService service = new ConversationNoteService(notes, conversations,
            mock(com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher.class));

    private final UUID companyId = UUID.randomUUID();
    private final Conversation conversation =
            Conversation.create(companyId, UUID.randomUUID(), null, "+5511999998888");
    private final UUID conversationId = conversation.getId();
    private final Actor ana = new Actor(UUID.randomUUID(), "Ana");
    private final Actor bruno = new Actor(UUID.randomUUID(), "Bruno");
    private final Note note = new Note(UUID.randomUUID(), "Prefere manhã", ana.userId(), "Ana", LocalDateTime.now());

    @BeforeEach
    void data() {
        when(conversations.findById(conversationId)).thenReturn(Optional.of(conversation));
        when(notes.find(companyId, conversationId, note.id())).thenReturn(Optional.of(note));
        when(notes.findRecent(eq(companyId), eq(conversationId), anyInt())).thenReturn(List.of(note));
    }

    @Test
    void anotar_naoMexeNaConversa() {
        assertEquals("ligar amanhã", service.add(companyId, conversationId, " ligar amanhã ", ana).body());

        verify(notes).add(eq(companyId), eq(conversationId), any());
        // Sem save: não muda última mensagem, espera nem contagem de não lidas.
        verify(conversations, never()).save(any());
    }

    @Test
    void conversaDeOutraEmpresa_naoExiste() {
        UUID other = UUID.randomUUID();
        assertThrows(OmnichannelNotFoundException.class, () -> service.add(other, conversationId, "x", ana));
        assertThrows(OmnichannelNotFoundException.class, () -> service.list(other, conversationId, ana, true));
        verify(notes, never()).add(any(), any(), any());
    }

    @Test
    void apagaSoOAutorOuQuemGerencia() {
        assertThrows(AccessDeniedException.class,
                () -> service.delete(companyId, conversationId, note.id(), bruno, false));
        verify(notes, never()).delete(any(), any());

        service.delete(companyId, conversationId, note.id(), ana, false);
        service.delete(companyId, conversationId, note.id(), bruno, true);
        verify(notes, times(2)).delete(companyId, note.id());
    }

    @Test
    void listaDizQuemPodeApagar() {
        assertEquals(List.of(true), service.list(companyId, conversationId, ana, false).stream()
                .map(ConversationNoteResponse::canDelete).toList());
        assertEquals(List.of(false), service.list(companyId, conversationId, bruno, false).stream()
                .map(ConversationNoteResponse::canDelete).toList());
    }
}
