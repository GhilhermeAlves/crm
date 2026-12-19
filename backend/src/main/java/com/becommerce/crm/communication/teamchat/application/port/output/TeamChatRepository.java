package com.becommerce.crm.communication.teamchat.application.port.output;

import com.becommerce.crm.communication.teamchat.application.dto.TeamMessageResponse;
import com.becommerce.crm.communication.teamchat.domain.TeamChatKind;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface TeamChatRepository {

    record Chat(UUID id, TeamChatKind kind, String name, UUID createdBy, String lastMessage,
                String lastAuthorName, LocalDateTime lastMessageAt, long unread) {
    }

    record Member(UUID id, String name) {
    }

    /** Conversas de que a pessoa participa, da mais recente para a mais antiga. */
    List<Chat> findByMember(UUID companyId, UUID userId);

    /** Vazio também quando a conversa existe mas a pessoa não participa. */
    Optional<Chat> findForMember(UUID companyId, UUID chatId, UUID userId);

    Map<UUID, List<Member>> findMembers(UUID companyId, Collection<UUID> chatIds);

    /** Devolve a conversa direta do par, criando se for a primeira vez. */
    UUID openDirect(UUID companyId, UUID userId, UUID otherId, LocalDateTime now);

    UUID createGroup(UUID companyId, String name, UUID createdBy, LocalDateTime now);

    /** Quem entra vê o histórico, sem que ele conte como não lido. */
    void addMembers(UUID companyId, UUID chatId, Collection<UUID> userIds, LocalDateTime now);

    void removeMember(UUID companyId, UUID chatId, UUID userId);

    void rename(UUID companyId, UUID chatId, String name);

    /** Apaga a conversa com as mensagens e os participantes. */
    void delete(UUID companyId, UUID chatId);

    /** As {@code limit} mais novas antes de {@code before}, em ordem de envio. */
    List<TeamMessageResponse> findMessages(UUID companyId, UUID chatId, Long before, int limit);

    TeamMessageResponse addMessage(UUID companyId, UUID chatId, UUID authorId, String authorName, String body,
                                   LocalDateTime now);

    void markRead(UUID companyId, UUID chatId, UUID userId, long upTo);
}
