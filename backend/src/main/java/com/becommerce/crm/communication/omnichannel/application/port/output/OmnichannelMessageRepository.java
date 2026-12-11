package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.shared.application.dto.PageResponse;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageStatus;

import java.util.Optional;
import java.util.UUID;

/** Porta de saída para mensagens omnichannel (RLS FORCE via GUC). */
public interface OmnichannelMessageRepository {

    Message save(Message message);

    /** Upsert por chave externa (idempotência do provedor) — retorna a mensagem persistida. */
    Message saveByExternalId(Message message);

    Optional<Message> findById(UUID id);

    Optional<Message> findByExternalMessageId(String externalId);

    Optional<Message> findByClientMessageId(UUID clientMessageId);

    PageResponse<Message> findByConversation(UUID conversationId, int page, int pageSize);

    /** As {@code limit} mensagens MAIS RECENTES da conversa, em ordem cronológica (contexto da IA). */
    java.util.List<Message> findRecentByConversation(UUID conversationId, int limit);

    /** Corpo da última mensagem da conversa (para a lista do Inbox). */
    Optional<String> findLastBodyByConversation(UUID conversationId);

    /**
     * Existe mensagem INBOUND do cliente depois de {@code after} na conversa?
     * Usada pelo processador de FollowUp (Sprint 22) para invalidar follow-up
     * obsoleto quando o cliente respondeu depois que ele foi criado.
     */
    boolean existsInboundAfter(UUID conversationId, java.time.LocalDateTime after);

    /** Houve qualquer OUTBOUND na conversa depois de {@code after}? */
    boolean existsOutboundAfter(UUID conversationId, java.time.LocalDateTime after);

    /** Substitui o corpo da mensagem (ex.: transcrição do áudio ou resumo da imagem/PDF). */
    void updateBody(UUID messageId, String body);

    /** O CRM enviou (OUTBOUND) este mesmo texto na conversa depois de {@code after}, ou ainda está enviando? */
    boolean existsOutboundWithBodyAfter(UUID conversationId, String body, java.time.LocalDateTime after);

    /** Reserva a mensagem PENDING para envio, uma única vez; {@code false} se já reservada. */
    boolean claimForSend(UUID companyId, UUID messageId, java.time.LocalDateTime now);

    /** A mensagem PENDING mais antiga da equipe na conversa, reservada ou não, atualizada depois de {@code after}. */
    Optional<Message> findFirstPendingFromTeam(UUID companyId, UUID conversationId, java.time.LocalDateTime after);

    /** FAILED → PENDING, liberando a reserva; {@code false} se a mensagem não estava em falha. */
    boolean requeueFailed(UUID companyId, UUID messageId, java.time.LocalDateTime now);

    /** PENDING → FAILED, a menos que um consumidor a tenha reservado depois de {@code claimedBefore}. */
    boolean expirePending(UUID companyId, UUID messageId, java.time.LocalDateTime claimedBefore, String error,
                          java.time.LocalDateTime now);

    /**
     * Aplica o status avisado pelo provedor, sem regressão (ver {@link MessageStatus#allowedFrom()}).
     * Retorna {@code true} se a mensagem mudou.
     */
    boolean updateStatusByExternalId(UUID companyId, String externalId, MessageStatus status, String error);
}