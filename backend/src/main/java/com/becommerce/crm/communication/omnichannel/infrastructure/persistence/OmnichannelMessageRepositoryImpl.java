package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.shared.application.dto.PageResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher.Change;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageAuthor;
import com.becommerce.crm.communication.omnichannel.domain.MessageOrigin;
import com.becommerce.crm.communication.omnichannel.domain.MessageDirection;
import com.becommerce.crm.communication.omnichannel.domain.MessageStatus;
import com.becommerce.crm.communication.omnichannel.domain.MessageType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Repository
public class OmnichannelMessageRepositoryImpl implements OmnichannelMessageRepository {

    private final OmnichannelMessageJpaRepository jpaRepository;

    private final InboxRealtimePublisher realtime;

    public OmnichannelMessageRepositoryImpl(OmnichannelMessageJpaRepository jpaRepository,
                                            InboxRealtimePublisher realtime) {
        this.jpaRepository = jpaRepository;
        this.realtime = realtime;
    }

    @Override
    public Message save(Message message) {
        Message saved = toDomain(jpaRepository.save(toEntity(message)));
        realtime.publish(saved.getCompanyId(), saved.getConversationId(),
                saved.getStatus() == MessageStatus.PENDING ? Change.MESSAGE_NEW : Change.MESSAGE_STATUS);
        return saved;
    }

    @Override
    public Message saveByExternalId(Message message) {
        OmnichannelMessageJpaEntity e = toEntity(message);
        jpaRepository.insertInboundIdempotent(
                e.getId(), e.getCompanyId(), e.getConversationId(), e.getChannelId(), e.getDirection(),
                e.getSenderPhone(), e.getRecipientPhone(), e.getType(), e.getBody(), e.getStatus(),
                e.getExternalMessageId(), e.getClientMessageId(), e.getProviderError(),
                e.getSentAt(), e.getReceivedAt(), e.getCreatedAt(), e.getUpdatedAt(), e.getSentBy(),
                e.getOrigin(), e.getSenderName());
        realtime.publish(message.getCompanyId(), message.getConversationId(), Change.MESSAGE_NEW);
        // Devolve a linha persistida (a existente se houve conflito) pela chave externa.
        return toDomain(jpaRepository.findByExternalMessageId(message.getExternalMessageId())
                .orElseGet(() -> jpaRepository.save(e)));
    }

    @Override
    public Optional<Message> findById(UUID id) {
        return jpaRepository.findById(id).map(OmnichannelMessageRepositoryImpl::toDomain);
    }

    @Override
    public Optional<Message> findByExternalMessageId(String externalId) {
        return jpaRepository.findByExternalMessageId(externalId).map(OmnichannelMessageRepositoryImpl::toDomain);
    }

    @Override
    public Optional<Message> findByClientMessageId(UUID clientMessageId) {
        return jpaRepository.findByClientMessageId(clientMessageId).map(OmnichannelMessageRepositoryImpl::toDomain);
    }

    @Override
    public PageResponse<Message> findByConversation(UUID conversationId, int page, int pageSize) {
        // Página 0 = mensagens mais recentes (páginas seguintes, mais antigas); o conteúdo
        // volta em ordem cronológica para o chat. Com ASC, conversas longas nunca exibiam
        // as mensagens novas.
        Page<OmnichannelMessageJpaEntity> result = jpaRepository.findByConversationIdOrderByCreatedAtDesc(
                conversationId, PageRequest.of(page, pageSize));
        java.util.List<Message> content = new java.util.ArrayList<>(
                result.stream().map(OmnichannelMessageRepositoryImpl::toDomain).toList());
        java.util.Collections.reverse(content);
        return PageResponse.of(content, page, pageSize, result.getTotalElements());
    }

    @Override
    public java.util.List<Message> findRecentByConversation(UUID conversationId, int limit) {
        java.util.List<Message> recent = new java.util.ArrayList<>(jpaRepository
                .findByConversationIdOrderByCreatedAtDesc(conversationId, PageRequest.of(0, limit))
                .stream().map(OmnichannelMessageRepositoryImpl::toDomain).toList());
        java.util.Collections.reverse(recent);
        return recent;
    }

    @Override
    public Optional<String> findLastBodyByConversation(UUID conversationId) {
        return jpaRepository.findFirstByConversationIdOrderByCreatedAtDesc(conversationId)
                .map(OmnichannelMessageJpaEntity::getBody);
    }

    @Override
    public boolean existsInboundAfter(UUID conversationId, LocalDateTime after) {
        return jpaRepository.existsByConversationIdAndDirectionAndCreatedAtAfter(
                conversationId, MessageDirection.INBOUND.name(), after);
    }

    @Override
    public boolean existsOutboundAfter(UUID conversationId, LocalDateTime after) {
        return jpaRepository.existsByConversationIdAndDirectionAndCreatedAtAfter(
                conversationId, MessageDirection.OUTBOUND.name(), after);
    }

    @Override
    public void updateBody(UUID messageId, String body) {
        jpaRepository.findById(messageId).ifPresent(e -> {
            e.setBody(body);
            e.setUpdatedAt(LocalDateTime.now());
            jpaRepository.save(e);
            realtime.publish(e.getCompanyId(), e.getConversationId(), Change.MESSAGE_STATUS);
        });
    }

    @Override
    public boolean existsOutboundWithBodyAfter(UUID conversationId, String body, LocalDateTime after) {
        return jpaRepository.existsOutboundWithBody(conversationId, body, after);
    }

    @Override
    public boolean claimForSend(UUID companyId, UUID messageId, LocalDateTime now) {
        return jpaRepository.claimForSend(companyId, messageId, now) > 0;
    }

    @Override
    public Optional<Message> findFirstPendingFromTeam(UUID companyId, UUID conversationId, LocalDateTime after) {
        return jpaRepository.findFirstPendingFromTeam(companyId, conversationId, after)
                .map(OmnichannelMessageRepositoryImpl::toDomain);
    }

    @Override
    public boolean requeueFailed(UUID companyId, UUID messageId, LocalDateTime now) {
        return statusChanged(companyId, jpaRepository.requeueFailed(companyId, messageId, now));
    }

    @Override
    public boolean expirePending(UUID companyId, UUID messageId, LocalDateTime claimedBefore, String error,
                                 LocalDateTime now) {
        return statusChanged(companyId,
                jpaRepository.expirePending(companyId, messageId, claimedBefore, error, now));
    }

    @Override
    public boolean updateStatusByExternalId(UUID companyId, String externalId, MessageStatus status, String error) {
        java.util.List<String> allowedFrom = status.allowedFrom().stream().map(Enum::name).toList();
        return !allowedFrom.isEmpty() && statusChanged(companyId, jpaRepository.updateStatusByExternalId(companyId,
                externalId, status.name(), error, LocalDateTime.now(), allowedFrom));
    }

    /** Estas atualizações não carregam a conversa: o aviso vai sem ela. */
    private boolean statusChanged(UUID companyId, int rows) {
        if (rows > 0) {
            realtime.publish(companyId, null, Change.MESSAGE_STATUS);
        }
        return rows > 0;
    }

    private static OmnichannelMessageJpaEntity toEntity(Message m) {
        OmnichannelMessageJpaEntity e = new OmnichannelMessageJpaEntity();
        e.setId(m.getId());
        e.setCompanyId(m.getCompanyId());
        e.setConversationId(m.getConversationId());
        e.setChannelId(m.getChannelId());
        e.setDirection(m.getDirection().name());
        e.setSenderPhone(m.getSenderPhone());
        e.setRecipientPhone(m.getRecipientPhone());
        e.setType(m.getType().name());
        e.setBody(m.getBody());
        e.setStatus(m.getStatus().name());
        e.setExternalMessageId(m.getExternalMessageId());
        e.setClientMessageId(m.getClientMessageId());
        e.setProviderError(m.getProviderError());
        e.setSentAt(m.getSentAt());
        e.setReceivedAt(m.getReceivedAt());
        e.setCreatedAt(m.getCreatedAt());
        e.setUpdatedAt(m.getUpdatedAt());
        e.setSentBy(m.getSentBy() != null ? m.getSentBy().name() : null);
        e.setOrigin(m.getOrigin().name());
        e.setSenderName(m.getSenderName());
        return e;
    }

    private static Message toDomain(OmnichannelMessageJpaEntity e) {
        Message message = Message.reconstitute(e.getId(), e.getCompanyId(), e.getConversationId(), e.getChannelId(),
                MessageDirection.valueOf(e.getDirection()), e.getSenderPhone(), e.getRecipientPhone(),
                MessageType.valueOf(e.getType()), e.getBody(), MessageStatus.valueOf(e.getStatus()),
                e.getExternalMessageId(), e.getClientMessageId(), e.getProviderError(),
                e.getSentAt(), e.getReceivedAt(), e.getCreatedAt(), e.getUpdatedAt());
        if (e.getSentBy() != null) {
            message.markSentBy(MessageAuthor.valueOf(e.getSentBy()));
        }
        message.markOrigin(e.getOrigin() != null ? MessageOrigin.valueOf(e.getOrigin()) : null, e.getSenderName());
        return message;
    }
}
