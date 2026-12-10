package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationNoteResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationNoteRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationNoteRepository.Note;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher.Change;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Anotações da equipe na conversa. Ficam em tabela própria e este serviço não conhece
 * mensagens nem a fila de envio: uma anotação não tem como chegar ao cliente ou à IA.
 */
@Service
public class ConversationNoteService {

    private static final int LIMIT = 200;

    private final ConversationNoteRepository notes;
    private final OmnichannelConversationRepository conversations;

    private final InboxRealtimePublisher realtime;

    public ConversationNoteService(ConversationNoteRepository notes,
                                   OmnichannelConversationRepository conversations,
                                   InboxRealtimePublisher realtime) {
        this.realtime = realtime;
        this.notes = notes;
        this.conversations = conversations;
    }

    @Transactional(readOnly = true)
    public List<ConversationNoteResponse> list(UUID companyId, UUID conversationId, Actor actor, boolean manager) {
        return inTenant(companyId, () -> {
            requireConversation(companyId, conversationId);
            return notes.findRecent(companyId, conversationId, LIMIT).stream()
                    .map(n -> toResponse(n, canDelete(n, actor, manager))).toList();
        });
    }

    @Transactional
    public ConversationNoteResponse add(UUID companyId, UUID conversationId, String body, Actor actor) {
        return inTenant(companyId, () -> {
            requireConversation(companyId, conversationId);
            Note note = new Note(UUID.randomUUID(), body.trim(), actor.userId(), actor.name(), LocalDateTime.now());
            notes.add(companyId, conversationId, note);
            realtime.publish(companyId, conversationId, Change.CONVERSATION_UPDATED);
            return toResponse(note, true);
        });
    }

    @Transactional
    public void delete(UUID companyId, UUID conversationId, UUID noteId, Actor actor, boolean manager) {
        inTenant(companyId, () -> {
            Note note = notes.find(companyId, conversationId, noteId)
                    .orElseThrow(() -> new OmnichannelNotFoundException(noteId, "Anotação"));
            if (!canDelete(note, actor, manager)) {
                throw new AccessDeniedException("Só quem escreveu a anotação ou um gestor pode apagá-la.");
            }
            notes.delete(companyId, noteId);
            realtime.publish(companyId, conversationId, Change.CONVERSATION_UPDATED);
            return null;
        });
    }

    private static boolean canDelete(Note note, Actor actor, boolean manager) {
        return manager || actor.userId().equals(note.authorId());
    }

    private static ConversationNoteResponse toResponse(Note n, boolean canDelete) {
        return new ConversationNoteResponse(n.id(), n.body(), n.authorName(), n.createdAt(), canDelete);
    }

    private void requireConversation(UUID companyId, UUID conversationId) {
        conversations.findById(conversationId).filter(c -> c.getCompanyId().equals(companyId))
                .orElseThrow(() -> new OmnichannelNotFoundException(conversationId, "Conversa"));
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> action) {
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            TenantContext.clear();
        }
    }
}
