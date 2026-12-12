package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.sales.pipeline.application.service.LeadEntryService;
import com.becommerce.crm.shared.application.dto.PageResponse;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Conversas que chegaram antes da entrada automática: cada uma vira lead (sem IA) e o contato
 * ganha o nome e a foto do perfil. Pode rodar de novo: o que já existe não se repete.
 */
@Service
public class ConversationBackfillService {

    private static final Logger log = LoggerFactory.getLogger(ConversationBackfillService.class);
    private static final int PAGE = 100;

    public record Result(int conversations, int failures) {
    }

    private final OmnichannelConversationRepository conversations;
    private final OmnichannelChannelRepository channels;
    private final LeadEntryService leadEntry;
    private final WhatsAppProfileService profile;

    public ConversationBackfillService(OmnichannelConversationRepository conversations,
                                       OmnichannelChannelRepository channels, LeadEntryService leadEntry,
                                       WhatsAppProfileService profile) {
        this.conversations = conversations;
        this.channels = channels;
        this.leadEntry = leadEntry;
        this.profile = profile;
    }

    public Result run(UUID companyId) {
        int done = 0;
        int failures = 0;
        Map<UUID, Optional<Channel>> channelCache = new HashMap<>();
        for (int page = 0; ; page++) {
            PageResponse<Conversation> batch = inTenant(companyId, page);
            for (Conversation conversation : batch.content()) {
                if (conversation.isGroup()) {
                    continue;
                }
                try {
                    TenantContext.setCompanyId(companyId);
                    Optional<Channel> channel = channelCache.computeIfAbsent(conversation.getChannelId(),
                            channels::findById);
                    if (channel.isEmpty()) {
                        continue;
                    }
                    leadEntry.messageReceived(companyId, conversation.getId(), channel.get(), null, null);
                    TenantContext.setCompanyId(companyId);
                    conversations.findById(conversation.getId())
                            .ifPresent(current -> profile.fill(companyId, current, channel.get(), null));
                    done++;
                } catch (RuntimeException e) {
                    failures++;
                    log.warn("[BACKFILL] company={} conversation={} falhou: {}", companyId, conversation.getId(),
                            e.getMessage());
                } finally {
                    TenantContext.clear();
                }
            }
            if (page + 1 >= batch.totalPages()) {
                break;
            }
        }
        log.info("[BACKFILL] company={} conversas={} falhas={}", companyId, done, failures);
        return new Result(done, failures);
    }

    private PageResponse<Conversation> inTenant(UUID companyId, int page) {
        try {
            TenantContext.setCompanyId(companyId);
            return conversations.findByCompany(companyId, page, PAGE);
        } finally {
            TenantContext.clear();
        }
    }
}
