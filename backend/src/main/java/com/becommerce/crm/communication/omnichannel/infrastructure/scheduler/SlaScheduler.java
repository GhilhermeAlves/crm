package com.becommerce.crm.communication.omnichannel.infrastructure.scheduler;

import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelInboxNotifier;
import com.becommerce.crm.communication.omnichannel.application.service.SlaService;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Confere os prazos das empresas que os usam. Com mais de uma instância, só a que gravar
 * a mudança de nível avisa.
 */
@Component
public class SlaScheduler {

    private static final Logger log = LoggerFactory.getLogger(SlaScheduler.class);

    private final SlaService slaService;
    private final OmnichannelInboxNotifier notifier;
    private final NamedParameterJdbcTemplate jdbc;

    public SlaScheduler(SlaService slaService, OmnichannelInboxNotifier notifier, NamedParameterJdbcTemplate jdbc) {
        this.slaService = slaService;
        this.notifier = notifier;
        this.jdbc = jdbc;
    }

    @Scheduled(fixedDelayString = "${omnichannel.sla.interval-ms:30000}")
    public void check() {
        List<UUID> companies = jdbc.query("SELECT company_id FROM app.omnichannel_sla_companies()",
                (rs, n) -> rs.getObject("company_id", UUID.class));
        for (UUID companyId : companies) {
            try {
                TenantContext.setCompanyId(companyId);
                // A transação do tick já terminou quando os avisos saem.
                for (SlaService.Alert alert : slaService.tick(companyId, LocalDateTime.now())) {
                    notify(companyId, alert);
                }
            } catch (RuntimeException e) {
                log.error("Falha ao conferir prazos (company={}): {}", companyId, e.getMessage());
            } finally {
                TenantContext.clear();
            }
        }
    }

    private void notify(UUID companyId, SlaService.Alert alert) {
        try {
            TenantContext.setCompanyId(companyId);
            notifier.notifyDeadline(companyId, alert.conversationId(), alert.assigneeId(), alert.customer(),
                    alert.target(), alert.critical());
        } catch (RuntimeException e) {
            log.warn("Falha ao avisar prazo (company={}, conversation={}): {}", companyId, alert.conversationId(),
                    e.getMessage());
        }
    }
}
