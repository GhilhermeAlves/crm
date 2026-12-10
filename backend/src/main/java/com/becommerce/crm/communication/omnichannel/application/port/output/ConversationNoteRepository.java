package com.becommerce.crm.communication.omnichannel.application.port.output;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationNoteRepository {

    record Note(UUID id, String body, UUID authorId, String authorName, LocalDateTime createdAt) {
    }

    /** As mais recentes, da mais antiga para a mais nova. */
    List<Note> findRecent(UUID companyId, UUID conversationId, int limit);

    Optional<Note> find(UUID companyId, UUID conversationId, UUID noteId);

    void add(UUID companyId, UUID conversationId, Note note);

    void delete(UUID companyId, UUID noteId);
}
