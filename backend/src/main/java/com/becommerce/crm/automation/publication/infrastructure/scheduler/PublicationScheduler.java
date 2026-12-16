package com.becommerce.crm.automation.publication.infrastructure.scheduler;

import com.becommerce.crm.automation.publication.application.port.input.PublicationUseCase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.scheduler.publications.enabled", havingValue = "true", matchIfMissing = false)
public class PublicationScheduler {

    private static final Logger log = LoggerFactory.getLogger(PublicationScheduler.class);
    private final JdbcTemplate jdbc;
    private final PublicationUseCase publicationUseCase;

    public PublicationScheduler(JdbcTemplate jdbc, PublicationUseCase publicationUseCase) {
        this.jdbc = jdbc;
        this.publicationUseCase = publicationUseCase;
    }

    @Scheduled(fixedDelayString = "${app.scheduler.publications.fixed-delay-ms:60000}")
    public void pollDuePublications() {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM app.publication_scheduler_candidates(20)");
        for (Map<String, Object> row : rows) {
            UUID companyId = (UUID) row.get("company_id");
            UUID publicationId = (UUID) row.get("publication_id");
            try {
                TenantContext.setCompanyId(companyId);
                publicationUseCase.publishNow(companyId, publicationId, null);
            } catch (Exception e) {
                log.warn("Falha ao publicar agendamento publicationId={} companyId={}: {}", publicationId, companyId, e.getMessage());
            } finally {
                TenantContext.clear();
            }
        }
    }
}
