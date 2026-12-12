package com.becommerce.crm.communication.omnichannel.infrastructure.scheduler;

import com.becommerce.crm.communication.omnichannel.application.service.ConversationFlowService;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppEventPublisher;
import com.becommerce.crm.communication.omnichannel.application.event.WhatsAppSendEvent;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Roda os passos dos fluxos que chegaram na hora e põe as mensagens na fila de envio. */
@Component
public class ConversationFlowScheduler {

    private static final Logger log = LoggerFactory.getLogger(ConversationFlowScheduler.class);
    private static final int MAX_PER_TICK = 200;

    private final ConversationFlowService service;
    private final WhatsAppEventPublisher eventPublisher;
    private final NamedParameterJdbcTemplate jdbc;

    public ConversationFlowScheduler(ConversationFlowService service, WhatsAppEventPublisher eventPublisher,
                                     NamedParameterJdbcTemplate jdbc) {
        this.service = service;
        this.eventPublisher = eventPublisher;
        this.jdbc = jdbc;
    }

    @Scheduled(fixedDelayString = "${omnichannel.flows.interval-ms:15000}")
    public void runDue() {
        LocalDateTime now = LocalDateTime.now();
        List<Due> due = jdbc.query("SELECT id, company_id FROM app.omnichannel_due_flow_runs(:now, :limit)",
                Map.of("now", now, "limit", MAX_PER_TICK),
                (rs, n) -> new Due(rs.getObject("id", UUID.class), rs.getObject("company_id", UUID.class)));
        for (Due d : due) {
            try {
                List<Message> sent = service.step(d.companyId(), d.id(), now);
                TenantContext.setCompanyId(d.companyId());
                for (Message m : sent) {
                    eventPublisher.publishSend(WhatsAppSendEvent.of(d.companyId(), m.getConversationId(), m.getId(),
                            m.getChannelId(), m.getRecipientPhone(), m.getBody()));
                }
            } catch (RuntimeException e) {
                log.warn("Passo de fluxo {} falhou (company={}): {}", d.id(), d.companyId(), e.getMessage());
                try {
                    service.fail(d.companyId(), d.id(), e.getMessage());
                } catch (RuntimeException again) {
                    log.error("Não foi possível marcar o fluxo {} como falho: {}", d.id(), again.getMessage());
                }
            } finally {
                TenantContext.clear();
            }
        }
    }

    private record Due(UUID id, UUID companyId) {
    }
}
