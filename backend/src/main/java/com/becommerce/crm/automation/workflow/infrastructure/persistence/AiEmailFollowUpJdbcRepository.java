package com.becommerce.crm.automation.workflow.infrastructure.persistence;

import com.becommerce.crm.automation.workflow.application.port.output.AiEmailFollowUpRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
public class AiEmailFollowUpJdbcRepository implements AiEmailFollowUpRepository {

    private static final Logger log = LoggerFactory.getLogger(AiEmailFollowUpJdbcRepository.class);

    private final NamedParameterJdbcTemplate jdbc;

    public AiEmailFollowUpJdbcRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Commit próprio: um rollback posterior da ação não pode apagar o follow-up de um e-mail já enviado. */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<FollowUp> start(FollowUp f) {
        List<FollowUp> rows = jdbc.query("""
                INSERT INTO ai_email_followups (id, company_id, workflow_id, opportunity_id, stage_id, contact_id,
                    agent_profile_id, objective, max_sends, every_hours, next_at)
                VALUES (:id, :c, :w, :o, :s, :ct, :a, :obj, :max, :every, :next)
                ON CONFLICT (workflow_id, opportunity_id, stage_id) DO NOTHING
                RETURNING *""", params(f), this::map);
        return rows.stream().findFirst();
    }

    @Override
    public List<FollowUp> due(UUID companyId, int limit) {
        return jdbc.query("""
                SELECT * FROM ai_email_followups
                 WHERE company_id = :c AND status = 'ATIVO' AND next_at <= CURRENT_TIMESTAMP
                 ORDER BY next_at LIMIT :limit""", Map.of("c", companyId, "limit", limit), this::map);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void save(FollowUp f) {
        int updated = jdbc.update("""
                UPDATE ai_email_followups SET sends = :sends, next_at = :next, last_subject = :subject,
                       failures = :failures, status = :status, stop_reason = :reason, updated_at = CURRENT_TIMESTAMP
                 WHERE id = :id AND company_id = :c""", params(f));
        if (updated != 1) {
            log.warn("Follow-up por e-mail não atualizado (id={}, linhas={}): tenant perdido?", f.id(), updated);
            throw new IllegalStateException("Follow-up por e-mail não foi salvo: " + f.id());
        }
    }

    @Override
    public List<UUID> dueCompanies() {
        return jdbc.queryForList("SELECT app.ai_email_followup_due_companies()", Map.of(), UUID.class);
    }

    @Override
    public Optional<OpportunityState> opportunity(UUID companyId, UUID opportunityId) {
        return jdbc.query("""
                SELECT stage_id, status, contact_id FROM opportunities WHERE company_id = :c AND id = :id""",
                Map.of("c", companyId, "id", opportunityId),
                (rs, n) -> new OpportunityState(rs.getObject("stage_id", UUID.class), rs.getString("status"),
                        rs.getObject("contact_id", UUID.class))).stream().findFirst();
    }

    @Override
    public boolean workflowActive(UUID companyId, UUID workflowId) {
        return jdbc.query("SELECT active FROM workflows WHERE company_id = :c AND id = :id",
                Map.of("c", companyId, "id", workflowId), (rs, n) -> rs.getBoolean(1))
                .stream().findFirst().orElse(false);
    }

    private MapSqlParameterSource params(FollowUp f) {
        return new MapSqlParameterSource()
                .addValue("id", f.id()).addValue("c", f.companyId()).addValue("w", f.workflowId())
                .addValue("o", f.opportunityId()).addValue("s", f.stageId()).addValue("ct", f.contactId())
                .addValue("a", f.agentProfileId()).addValue("obj", f.objective())
                .addValue("max", f.maxSends()).addValue("every", f.everyHours())
                .addValue("next", f.nextAt()).addValue("sends", f.sends()).addValue("subject", f.lastSubject())
                .addValue("failures", f.failures()).addValue("status", f.status())
                .addValue("reason", f.stopReason());
    }

    private FollowUp map(ResultSet rs, int n) throws SQLException {
        return new FollowUp(rs.getObject("id", UUID.class), rs.getObject("company_id", UUID.class),
                rs.getObject("workflow_id", UUID.class), rs.getObject("opportunity_id", UUID.class),
                rs.getObject("stage_id", UUID.class), rs.getObject("contact_id", UUID.class),
                rs.getObject("agent_profile_id", UUID.class), rs.getString("objective"), rs.getInt("sends"),
                rs.getInt("max_sends"), rs.getInt("every_hours"),
                rs.getObject("next_at", LocalDateTime.class), rs.getString("last_subject"), rs.getInt("failures"),
                rs.getString("status"), rs.getString("stop_reason"));
    }
}
