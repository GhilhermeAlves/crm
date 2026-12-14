package com.becommerce.crm.automation.workflow.infrastructure.scheduler;

import com.becommerce.crm.automation.workflow.domain.event.WorkflowTriggerEvent;
import com.becommerce.crm.identity.application.port.output.EventPublisher;
import com.becommerce.crm.masterdata.company.application.port.output.CompanyRepository;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Gatilho "Negócio parado" (OPPORTUNITY_STALLED): de hora em hora, para cada workflow ativo com
 * esse gatilho, publica os negócios abertos que estão na mesma etapa há {@code stalled_after_hours}.
 * O eventId é fixo por (workflow, negócio, etapa) e os runs são únicos por evento: o mesmo negócio
 * na mesma etapa dispara uma vez só; ao mudar de etapa, pode disparar de novo.
 */
@Component
public class WorkflowStalledOpportunityScanner {

    private static final Logger log = LoggerFactory.getLogger(WorkflowStalledOpportunityScanner.class);
    static final int MAX_PER_WORKFLOW = 500;

    private final NamedParameterJdbcTemplate jdbc;
    private final EventPublisher eventPublisher;
    private final CompanyRepository companyRepository;

    public WorkflowStalledOpportunityScanner(NamedParameterJdbcTemplate jdbc, EventPublisher eventPublisher,
                                             CompanyRepository companyRepository) {
        this.jdbc = jdbc;
        this.companyRepository = companyRepository;
        this.eventPublisher = eventPublisher;
    }

    @Scheduled(cron = "${workflow.stalled.cron:0 15 * * * *}")
    public void scan() {
        for (UUID companyId : companyRepository.findAllIds()) {
            TenantContext.setCompanyId(companyId);
            try {
                scanCompany(companyId);
            } catch (RuntimeException e) {
                log.error("Falha na varredura de negócios parados (company={}): {}", companyId, e.getMessage());
            } finally {
                TenantContext.clear();
            }
        }
    }

    void scanCompany(UUID companyId) {
        MapSqlParameterSource c = new MapSqlParameterSource("c", companyId);
        List<Map<String, Object>> workflows = jdbc.queryForList("""
                SELECT id, stalled_after_hours FROM workflows
                 WHERE company_id = :c AND active AND trigger = 'OPPORTUNITY_STALLED'
                   AND stalled_after_hours IS NOT NULL""", c);
        for (Map<String, Object> w : workflows) {
            UUID workflowId = (UUID) w.get("id");
            int hours = ((Number) w.get("stalled_after_hours")).intValue();
            List<Map<String, Object>> stalled = jdbc.queryForList("""
                    SELECT o.id, o.contact_id, o.stage_id, o.value, s.name AS stage_name,
                           EXTRACT(EPOCH FROM (CURRENT_TIMESTAMP - since.at)) / 3600 AS hours
                      FROM opportunities o
                      JOIN stages s ON s.id = o.stage_id
                      CROSS JOIN LATERAL (
                          SELECT COALESCE(MAX(h.changed_at), o.created_at) AS at
                            FROM opportunity_history h
                           WHERE h.opportunity_id = o.id AND h.to_stage_id = o.stage_id) since
                     WHERE o.company_id = :c AND o.status = 'OPEN'
                       AND since.at <= CURRENT_TIMESTAMP - make_interval(hours => :hours)
                     LIMIT :max""", new MapSqlParameterSource("c", companyId).addValue("hours", hours)
                    .addValue("max", MAX_PER_WORKFLOW));
            for (Map<String, Object> o : stalled) {
                eventPublisher.publish(WorkflowTriggerEvent.opportunityStalled(companyId, workflowId,
                        (UUID) o.get("id"), (UUID) o.get("contact_id"), (UUID) o.get("stage_id"),
                        (String) o.get("stage_name"), (BigDecimal) o.get("value"),
                        ((Number) o.get("hours")).longValue()));
                TenantContext.setCompanyId(companyId);
            }
        }
    }
}
