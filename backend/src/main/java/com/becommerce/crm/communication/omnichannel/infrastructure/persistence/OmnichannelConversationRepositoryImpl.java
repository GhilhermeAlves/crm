package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.shared.application.dto.PageResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher.Change;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationMode;
import com.becommerce.crm.communication.omnichannel.domain.ConversationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class OmnichannelConversationRepositoryImpl implements OmnichannelConversationRepository {

    private final OmnichannelConversationJpaRepository jpaRepository;

    private final InboxRealtimePublisher realtime;

    public OmnichannelConversationRepositoryImpl(OmnichannelConversationJpaRepository jpaRepository,
                                                 InboxRealtimePublisher realtime) {
        this.jpaRepository = jpaRepository;
        this.realtime = realtime;
    }

    @Override
    public Conversation save(Conversation conversation) {
        Conversation saved = toDomain(jpaRepository.save(toEntity(conversation)));
        realtime.publish(saved.getCompanyId(), saved.getId(), Change.CONVERSATION_UPDATED);
        return saved;
    }

    @Override
    public Optional<Conversation> findById(UUID id) {
        return jpaRepository.findById(id).map(OmnichannelConversationRepositoryImpl::toDomain);
    }

    @Override
    public Optional<Conversation> findByCompanyAndChannelAndPhone(UUID companyId, UUID channelId, String externalPhone) {
        return jpaRepository.findByCompanyIdAndChannelIdAndExternalPhone(companyId, channelId, externalPhone)
                .map(OmnichannelConversationRepositoryImpl::toDomain);
    }

    @Override
    public PageResponse<Conversation> findByCompany(UUID companyId, int page, int pageSize) {
        Page<OmnichannelConversationJpaEntity> result = jpaRepository.findByCompanyIdOrderByLastMessageAtDesc(
                companyId, PageRequest.of(page, pageSize, Sort.by(Sort.Direction.DESC, "lastMessageAt")));
        return PageResponse.of(result.stream().map(OmnichannelConversationRepositoryImpl::toDomain).toList(),
                page, pageSize, result.getTotalElements());
    }

    @Override
    public long countUnreadByCompany(UUID companyId) {
        return jpaRepository.countByCompanyIdAndUnreadCountGreaterThan(companyId, 0);
    }

    @Override
    public void restoreWaitingAfterFailure(UUID companyId, String externalMessageId) {
        jpaRepository.restoreWaitingAfterFailure(companyId, externalMessageId);
    }

    private static OmnichannelConversationJpaEntity toEntity(Conversation c) {
        OmnichannelConversationJpaEntity e = new OmnichannelConversationJpaEntity();
        e.setId(c.getId());
        e.setCompanyId(c.getCompanyId());
        e.setChannelId(c.getChannelId());
        e.setContactId(c.getContactId());
        e.setExternalPhone(c.getExternalPhone());
        e.setStatus(c.getStatus().name());
        e.setHandoffMode(c.getMode().name());
        e.setHumanUntil(c.getHumanUntil());
        e.setLastMessageAt(c.getLastMessageAt());
        e.setUnreadCount(c.getUnreadCount());
        e.setCreatedAt(c.getCreatedAt());
        e.setUpdatedAt(c.getUpdatedAt());
        e.setAssigneeId(c.getAssigneeId());
        e.setQueueId(c.getQueueId());
        e.setWaitingSince(c.getWaitingSince());
        e.setFirstResponseAt(c.getFirstResponseAt());
        e.setSnoozedUntil(c.getSnoozedUntil());
        e.setGroup(c.isGroup());
        return e;
    }

    private static Conversation toDomain(OmnichannelConversationJpaEntity e) {
        Conversation c = Conversation.reconstitute(e.getId(), e.getCompanyId(), e.getChannelId(), e.getContactId(),
                e.getExternalPhone(), ConversationStatus.valueOf(e.getStatus()),
                ConversationMode.valueOf(e.getHandoffMode()), e.getLastMessageAt(),
                e.getUnreadCount(), e.getCreatedAt(), e.getUpdatedAt());
        c.restoreHumanUntil(e.getHumanUntil());
        c.restoreInbox(e.getAssigneeId(), e.getQueueId(), e.getWaitingSince(), e.getFirstResponseAt(),
                e.getSnoozedUntil(), e.isGroup());
        return c;
    }
}
