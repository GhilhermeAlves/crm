package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface OmnichannelConversationJpaRepository extends JpaRepository<OmnichannelConversationJpaEntity, UUID> {

    Optional<OmnichannelConversationJpaEntity> findByCompanyIdAndChannelIdAndExternalPhone(
            UUID companyId, UUID channelId, String externalPhone);

    Page<OmnichannelConversationJpaEntity> findByCompanyIdOrderByLastMessageAtDesc(
            UUID companyId, Pageable pageable);

    long countByCompanyIdAndUnreadCountGreaterThan(UUID companyId, int unreadCount);

    /**
     * Espera = primeira mensagem do contato depois da última resposta que saiu de fato.
     * Conversa finalizada ou que já está esperando não muda.
     */
    @Modifying
    @Query(value = """
            UPDATE omnichannel_conversations c
            SET waiting_since = CASE
                    WHEN c.waiting_since IS NOT NULL OR c.status <> 'OPEN' THEN c.waiting_since
                    ELSE (SELECT MIN(i.created_at) FROM omnichannel_messages i
                           WHERE i.conversation_id = c.id AND i.direction = 'INBOUND'
                             AND NOT EXISTS (SELECT 1 FROM omnichannel_messages o
                                              WHERE o.conversation_id = c.id AND o.direction = 'OUTBOUND'
                                                AND o.status IN ('SENT', 'DELIVERED', 'READ')
                                                AND o.created_at > i.created_at)) END,
                first_response_at = CASE
                    WHEN c.first_response_at IS NULL THEN NULL
                    ELSE (SELECT MIN(COALESCE(o.sent_at, o.created_at)) FROM omnichannel_messages o
                           WHERE o.conversation_id = c.id AND o.direction = 'OUTBOUND'
                             AND o.status IN ('SENT', 'DELIVERED', 'READ')) END
            WHERE c.company_id = :companyId
              AND c.id = (SELECT m.conversation_id FROM omnichannel_messages m
                           WHERE m.company_id = :companyId AND m.external_message_id = :externalMessageId)
            """, nativeQuery = true)
    int restoreWaitingAfterFailure(@Param("companyId") UUID companyId,
                                   @Param("externalMessageId") String externalMessageId);
}
