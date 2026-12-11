package com.becommerce.crm.communication.omnichannel.infrastructure.scheduler;

import com.becommerce.crm.communication.omnichannel.application.event.WhatsAppSendEvent;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelInboxNotifier;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppEventPublisher;
import com.becommerce.crm.communication.omnichannel.application.service.ScheduledMessageService;
import com.becommerce.crm.communication.omnichannel.application.service.ScheduledMessageService.Outcome;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Coloca na fila de envio as mensagens programadas que chegaram na hora. */
@Component
public class ScheduledMessageScheduler {

    private static final Logger log = LoggerFactory.getLogger(ScheduledMessageScheduler.class);
    private static final int MAX_PER_TICK = 200;

    private final ScheduledMessageService service;
    private final WhatsAppEventPublisher eventPublisher;
    private final OmnichannelInboxNotifier notifier;
    private final NamedParameterJdbcTemplate jdbc;

    public ScheduledMessageScheduler(ScheduledMessageService service, WhatsAppEventPublisher eventPublisher,
                                     OmnichannelInboxNotifier notifier, NamedParameterJdbcTemplate jdbc) {
        this.service = service;
        this.eventPublisher = eventPublisher;
        this.notifier = notifier;
        this.jdbc = jdbc;
    }

    @Scheduled(fixedDelayString = "${omnichannel.scheduled.interval-ms:30000}")
    public void sendDue() {
        LocalDateTime now = LocalDateTime.now();
        List<Due> due = jdbc.query("SELECT id, company_id FROM app.omnichannel_due_schedules(:now, :limit)",
                Map.of("now", now, "limit", MAX_PER_TICK),
                (rs, n) -> new Due(rs.getObject("id", UUID.class), rs.getObject("company_id", UUID.class)));
        for (Due d : due) {
            try {
                TenantContext.setCompanyId(d.companyId());
                service.run(d.companyId(), d.id(), now).ifPresent(outcome -> finish(d.companyId(), outcome));
            } catch (RuntimeException e) {
                log.error("Falha ao enviar mensagem programada {} (company={}): {}", d.id(), d.companyId(),
                        e.getMessage());
            } finally {
                TenantContext.clear();
            }
        }
    }

    /** Se a fila estiver fora do ar, a mensagem fica pendente e a recuperação a republica. */
    private void finish(UUID companyId, Outcome outcome) {
        TenantContext.setCompanyId(companyId);
        Message m = outcome.message();
        if (m != null) {
            eventPublisher.publishSend(WhatsAppSendEvent.of(companyId, m.getConversationId(), m.getId(),
                    m.getChannelId(), m.getRecipientPhone(), m.getBody()));
        } else if (outcome.notifyUserId() != null) {
            notifier.notifyScheduleFailed(companyId, outcome.conversationId(), outcome.notifyUserId(),
                    outcome.failure());
        }
    }

    private record Due(UUID id, UUID companyId) {
    }
}
