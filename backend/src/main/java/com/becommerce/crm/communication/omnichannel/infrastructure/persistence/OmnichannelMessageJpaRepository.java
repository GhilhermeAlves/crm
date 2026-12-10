package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface OmnichannelMessageJpaRepository extends JpaRepository<OmnichannelMessageJpaEntity, UUID> {

    Optional<OmnichannelMessageJpaEntity> findByExternalMessageId(String externalMessageId);

    Optional<OmnichannelMessageJpaEntity> findByClientMessageId(UUID clientMessageId);

    Page<OmnichannelMessageJpaEntity> findByConversationIdOrderByCreatedAtDesc(UUID conversationId, Pageable pageable);

    Optional<OmnichannelMessageJpaEntity> findFirstByConversationIdOrderByCreatedAtDesc(UUID conversationId);

    /** True se existe mensagem INBOUND criada depois de {@code after} na conversa (staleness de FollowUp). */
    boolean existsByConversationIdAndDirectionAndCreatedAtAfter(
            UUID conversationId, String direction, LocalDateTime after);

    /** Mesmo texto enviado há pouco ou ainda em envio (o eco pode chegar antes da confirmação). */
    @Query("""
            SELECT COUNT(m) > 0 FROM OmnichannelMessageJpaEntity m
            WHERE m.conversationId = :conversationId AND m.direction = 'OUTBOUND' AND m.body = :body
              AND (m.createdAt > :after OR m.status = 'PENDING')
            """)
    boolean existsOutboundWithBody(@Param("conversationId") UUID conversationId, @Param("body") String body,
                                   @Param("after") LocalDateTime after);

    @Modifying
    @Query(value = """
            UPDATE omnichannel_messages SET send_claimed_at = :now
            WHERE id = :id AND company_id = :companyId AND status = 'PENDING' AND send_claimed_at IS NULL
            """, nativeQuery = true)
    int claimForSend(@Param("companyId") UUID companyId, @Param("id") UUID id, @Param("now") LocalDateTime now);

    @Query(value = """
            SELECT * FROM omnichannel_messages
            WHERE conversation_id = :conversationId AND company_id = :companyId AND status = 'PENDING'
              AND direction = 'OUTBOUND' AND sent_by = 'HUMAN' AND updated_at > :after
            ORDER BY created_at, id LIMIT 1
            """, nativeQuery = true)
    Optional<OmnichannelMessageJpaEntity> findFirstPendingFromTeam(
            @Param("companyId") UUID companyId, @Param("conversationId") UUID conversationId,
            @Param("after") LocalDateTime after);

    @Modifying
    @Query(value = """
            UPDATE omnichannel_messages
            SET status = 'PENDING', provider_error = NULL, external_message_id = NULL,
                send_claimed_at = NULL, updated_at = :now
            WHERE id = :id AND company_id = :companyId AND status = 'FAILED' AND direction = 'OUTBOUND'
            """, nativeQuery = true)
    int requeueFailed(@Param("companyId") UUID companyId, @Param("id") UUID id, @Param("now") LocalDateTime now);

    @Modifying
    @Query(value = """
            UPDATE omnichannel_messages
            SET status = 'FAILED', provider_error = :error, updated_at = :now
            WHERE id = :id AND company_id = :companyId AND status = 'PENDING'
              AND (send_claimed_at IS NULL OR send_claimed_at < :claimedBefore)
            """, nativeQuery = true)
    int expirePending(@Param("companyId") UUID companyId, @Param("id") UUID id,
                      @Param("claimedBefore") LocalDateTime claimedBefore, @Param("error") String error,
                      @Param("now") LocalDateTime now);

    /** Insert idempotente por (company_id, external_message_id) — ON CONFLICT DO NOTHING. */
    @Modifying
    @Query(value = """
            INSERT INTO omnichannel_messages
                (id, company_id, conversation_id, channel_id, direction, sender_phone,
                 recipient_phone, type, body, status, external_message_id, client_message_id,
                 provider_error, sent_at, received_at, created_at, updated_at, sent_by,
                 origin, sender_name)
            VALUES (:id, :companyId, :conversationId, :channelId, :direction, :senderPhone,
                    :recipientPhone, :type, :body, :status, :externalMessageId, :clientMessageId,
                    :providerError, :sentAt, :receivedAt, :createdAt, :updatedAt, :sentBy,
                    :origin, :senderName)
            ON CONFLICT (company_id, external_message_id) DO NOTHING
            """, nativeQuery = true)
    int insertInboundIdempotent(
            @Param("id") UUID id,
            @Param("companyId") UUID companyId,
            @Param("conversationId") UUID conversationId,
            @Param("channelId") UUID channelId,
            @Param("direction") String direction,
            @Param("senderPhone") String senderPhone,
            @Param("recipientPhone") String recipientPhone,
            @Param("type") String type,
            @Param("body") String body,
            @Param("status") String status,
            @Param("externalMessageId") String externalMessageId,
            @Param("clientMessageId") UUID clientMessageId,
            @Param("providerError") String providerError,
            @Param("sentAt") LocalDateTime sentAt,
            @Param("receivedAt") LocalDateTime receivedAt,
            @Param("createdAt") LocalDateTime createdAt,
            @Param("updatedAt") LocalDateTime updatedAt,
            @Param("sentBy") String sentBy,
            @Param("origin") String origin,
            @Param("senderName") String senderName);

    @Modifying
    @Query(value = """
            UPDATE omnichannel_messages
            SET status = :status, provider_error = :providerError, updated_at = :updatedAt
            WHERE external_message_id = :externalMessageId AND company_id = :companyId
              AND status IN (:allowedFrom)
            """, nativeQuery = true)
    int updateStatusByExternalId(
            @Param("companyId") UUID companyId,
            @Param("externalMessageId") String externalMessageId,
            @Param("status") String status,
            @Param("providerError") String providerError,
            @Param("updatedAt") LocalDateTime updatedAt,
            @Param("allowedFrom") java.util.Collection<String> allowedFrom);
}
