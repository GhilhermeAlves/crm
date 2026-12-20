package com.becommerce.crm.automation.workflow.infrastructure.scheduler;

import com.becommerce.crm.automation.workflow.application.port.output.AiEmailFollowUpRepository;
import com.becommerce.crm.automation.workflow.application.service.AiEmailFollowUpService;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** De 15 em 15 min: envia os follow-ups por e-mail vencidos (até 50 por empresa por rodada). */
@Component
public class AiEmailFollowUpScanner {

    static final int PER_COMPANY = 50;
    private static final Logger log = LoggerFactory.getLogger(AiEmailFollowUpScanner.class);

    private final AiEmailFollowUpRepository repo;
    private final AiEmailFollowUpService service;

    public AiEmailFollowUpScanner(AiEmailFollowUpRepository repo, AiEmailFollowUpService service) {
        this.repo = repo;
        this.service = service;
    }

    @Scheduled(cron = "${workflow.ai-email.cron:0 */15 * * * *}")
    public void run() {
        for (UUID companyId : repo.dueCompanies()) {
            try {
                TenantContext.setCompanyId(companyId);
                for (AiEmailFollowUpRepository.FollowUp f : repo.due(companyId, PER_COMPANY)) {
                    try {
                        service.process(f);
                    } catch (RuntimeException e) {
                        log.warn("Follow-up por e-mail falhou (company={}, followUp={}): {}",
                                companyId, f.id(), e.getMessage());
                    }
                }
            } catch (RuntimeException e) {
                log.warn("Follow-ups por e-mail da empresa {} falharam: {}", companyId, e.getMessage());
            } finally {
                TenantContext.clear();
            }
        }
    }
}
