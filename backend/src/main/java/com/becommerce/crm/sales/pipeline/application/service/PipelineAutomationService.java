package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.sales.pipeline.application.dto.MarkLostRequest;
import com.becommerce.crm.sales.pipeline.application.dto.MarkWonRequest;
import com.becommerce.crm.sales.pipeline.application.dto.MoveOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.dto.PipelineAutomation;
import com.becommerce.crm.sales.pipeline.application.dto.UpdateOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.port.in.OpportunityUseCase;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineValidationException;
import com.becommerce.crm.shared.event.FunnelSignal;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Move o negócio aberto do contato quando a agenda, o orçamento ou o financeiro avançam (V208).
 *
 * <p>Regras: cada fato age uma vez (pipeline_automation_log); agenda e orçamento só AVANÇAM o
 * negócio (nunca o puxam de volta), o que evita idas e vindas; a falta pode mover para qualquer
 * etapa configurada ou marcar como perdido; o pagamento só ganha o negócio quando o orçamento
 * aprovado está todo quitado.</p>
 */
@Service
public class PipelineAutomationService {

    private static final Logger log = LoggerFactory.getLogger(PipelineAutomationService.class);
    static final String NO_SHOW_REASON = "Não compareceu à consulta.";

    private final NamedParameterJdbcTemplate jdbc;
    private final OpportunityUseCase opportunities;

    public PipelineAutomationService(NamedParameterJdbcTemplate jdbc, OpportunityUseCase opportunities) {
        this.jdbc = jdbc;
        this.opportunities = opportunities;
    }

    // ------------------------------------------------------------------ configuração

    @Transactional(readOnly = true)
    public PipelineAutomation get(UUID companyId, UUID pipelineId) {
        return inTenant(companyId, () -> find(companyId, pipelineId).orElse(PipelineAutomation.DEFAULT));
    }

    @Transactional
    public PipelineAutomation save(UUID companyId, UUID pipelineId, PipelineAutomation a) {
        return inTenant(companyId, () -> {
            Integer owned = jdbc.queryForObject("SELECT COUNT(*) FROM pipelines WHERE company_id = :c AND id = :p",
                    p(companyId).addValue("p", pipelineId), Integer.class);
            if (owned == null || owned == 0) {
                throw new PipelineValidationException("Pipeline não encontrado.");
            }
            for (UUID stage : new UUID[] {a.appointmentStageId(), a.attendedStageId(), a.noShowStageId(),
                    a.budgetApprovedStageId()}) {
                if (stage != null && stageOrder(companyId, pipelineId, stage) == null) {
                    throw new PipelineValidationException("A etapa escolhida não é deste funil.");
                }
            }
            jdbc.update("""
                    INSERT INTO pipeline_automation (pipeline_id, company_id, enabled, appointment_stage_id,
                        attended_stage_id, no_show_stage_id, no_show_mark_lost, budget_approved_stage_id,
                        budget_updates_value, won_on_payment)
                    VALUES (:p, :c, :enabled, :appt, :attended, :noShow, :markLost, :budget, :budgetValue, :won)
                    ON CONFLICT (pipeline_id) DO UPDATE SET enabled = EXCLUDED.enabled,
                        appointment_stage_id = EXCLUDED.appointment_stage_id,
                        attended_stage_id = EXCLUDED.attended_stage_id,
                        no_show_stage_id = EXCLUDED.no_show_stage_id,
                        no_show_mark_lost = EXCLUDED.no_show_mark_lost,
                        budget_approved_stage_id = EXCLUDED.budget_approved_stage_id,
                        budget_updates_value = EXCLUDED.budget_updates_value,
                        won_on_payment = EXCLUDED.won_on_payment, updated_at = CURRENT_TIMESTAMP
                    """, p(companyId).addValue("p", pipelineId).addValue("enabled", a.enabled())
                    .addValue("appt", a.appointmentStageId()).addValue("attended", a.attendedStageId())
                    .addValue("noShow", a.noShowStageId()).addValue("markLost", a.noShowMarkLost())
                    .addValue("budget", a.budgetApprovedStageId())
                    .addValue("budgetValue", a.budgetUpdatesValue()).addValue("won", a.wonOnPayment()));
            return find(companyId, pipelineId).orElse(PipelineAutomation.DEFAULT);
        });
    }

    // ------------------------------------------------------------------ execução

    /** Roda em transação própria, depois do commit de quem gerou o fato: falha aqui não desfaz a origem. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void handle(FunnelSignal s) {
        if (s == null || s.companyId() == null || (s.contactId() == null && s.opportunityId() == null)) {
            return;
        }
        UUID companyId = s.companyId();
        Optional<Target> target = inTenant(companyId, () -> target(s));
        if (target.isEmpty()) {
            return;
        }
        Target t = target.get();
        PipelineAutomation rule = t.rule();
        if (s.kind() == FunnelSignal.Kind.PAYMENT_SETTLED && !rule.wonOnPayment()) {
            return;
        }
        // Idempotência: o mesmo fato (mesma chave) não age duas vezes.
        boolean first = inTenant(companyId, () -> jdbc.update("""
                INSERT INTO pipeline_automation_log (company_id, event_key) VALUES (:c, :k)
                ON CONFLICT DO NOTHING""", p(companyId).addValue("k", s.key())) > 0);
        if (!first) {
            return;
        }
        switch (s.kind()) {
            case APPOINTMENT_CREATED -> advance(companyId, t, rule.appointmentStageId());
            case ATTENDED -> advance(companyId, t, rule.attendedStageId());
            case NO_SHOW -> {
                if (rule.noShowMarkLost()) {
                    opportunities.markLost(companyId, t.opportunityId(), new MarkLostRequest(NO_SHOW_REASON), null);
                } else if (rule.noShowStageId() != null && !rule.noShowStageId().equals(t.stageId())) {
                    move(companyId, t, rule.noShowStageId());
                }
            }
            case BUDGET_APPROVED -> {
                if (rule.budgetUpdatesValue() && s.amount() != null && s.amount().signum() > 0) {
                    opportunities.update(companyId, t.opportunityId(),
                            new UpdateOpportunityRequest(null, s.amount(), null, null, null), null);
                }
                advance(companyId, t, rule.budgetApprovedStageId());
            }
            case PAYMENT_SETTLED -> opportunities.markWon(companyId, t.opportunityId(),
                    new MarkWonRequest(null, "Pagamento do orçamento quitado."), null);
        }
        log.info("Funil automático: {} moveu o negócio {} (company={})", s.kind(), t.opportunityId(), companyId);
    }

    /** Só avança: etapa configurada depois da atual. */
    private void advance(UUID companyId, Target t, UUID stageId) {
        if (stageId == null || stageId.equals(t.stageId())) {
            return;
        }
        Integer to = inTenant(companyId, () -> stageOrder(companyId, t.pipelineId(), stageId));
        if (to != null && to > t.stageOrder()) {
            move(companyId, t, stageId);
        }
    }

    private void move(UUID companyId, Target t, UUID stageId) {
        opportunities.move(companyId, t.opportunityId(),
                new MoveOpportunityRequest(null, "Movido automaticamente.", stageId, null, null), null);
    }

    private record Target(UUID opportunityId, UUID pipelineId, UUID stageId, int stageOrder,
                          PipelineAutomation rule) {
    }

    /** O negócio indicado (se aberto) ou o aberto mais recente do contato num funil com automação ligada. */
    private Optional<Target> target(FunnelSignal s) {
        MapSqlParameterSource params = p(s.companyId()).addValue("o", s.opportunityId())
                .addValue("contact", s.contactId());
        List<Target> rows = jdbc.query("""
                SELECT o.id, o.pipeline_id, o.stage_id, st."order" AS stage_order, a.*
                  FROM opportunities o
                  JOIN pipeline_automation a ON a.pipeline_id = o.pipeline_id AND a.enabled
                  JOIN stages st ON st.id = o.stage_id
                 WHERE o.company_id = :c AND o.status = 'OPEN'
                   AND (o.id = CAST(:o AS uuid) OR (CAST(:o AS uuid) IS NULL AND o.contact_id = CAST(:contact AS uuid)))
                 ORDER BY o.updated_at DESC LIMIT 1
                """, params, (rs, n) -> new Target(rs.getObject("id", UUID.class),
                rs.getObject("pipeline_id", UUID.class), rs.getObject("stage_id", UUID.class),
                rs.getInt("stage_order"), map(rs)));
        if (rows.isEmpty() && s.opportunityId() != null && s.contactId() != null) {
            // Negócio indicado já fechado ou sem automação: tenta o aberto do contato.
            return target(new FunnelSignal(s.companyId(), s.kind(), s.contactId(), null, s.key(), s.amount()));
        }
        return rows.stream().findFirst();
    }

    private Optional<PipelineAutomation> find(UUID companyId, UUID pipelineId) {
        return jdbc.query("SELECT * FROM pipeline_automation WHERE company_id = :c AND pipeline_id = :p",
                p(companyId).addValue("p", pipelineId), (rs, n) -> map(rs)).stream().findFirst();
    }

    private Integer stageOrder(UUID companyId, UUID pipelineId, UUID stageId) {
        List<Integer> orders = jdbc.queryForList("""
                SELECT "order" FROM stages WHERE company_id = :c AND pipeline_id = :p AND id = :s""",
                p(companyId).addValue("p", pipelineId).addValue("s", stageId), Integer.class);
        return orders.isEmpty() ? null : orders.get(0);
    }

    private static PipelineAutomation map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new PipelineAutomation(rs.getBoolean("enabled"), rs.getObject("appointment_stage_id", UUID.class),
                rs.getObject("attended_stage_id", UUID.class), rs.getObject("no_show_stage_id", UUID.class),
                rs.getBoolean("no_show_mark_lost"), rs.getObject("budget_approved_stage_id", UUID.class),
                rs.getBoolean("budget_updates_value"), rs.getBoolean("won_on_payment"));
    }

    /** Pagamento: o lançamento é de um orçamento aprovado e todas as parcelas dele estão pagas? */
    @Transactional(readOnly = true)
    public Optional<Map<String, Object>> settledBudget(UUID companyId, UUID transactionId) {
        return inTenant(companyId, () -> jdbc.queryForList("""
                SELECT b.id AS budget_id, b.contact_id
                  FROM budget_transactions bt
                  JOIN budgets b ON b.id = bt.budget_id AND b.status = 'APPROVED'
                 WHERE bt.company_id = :c AND bt.transaction_id = :t
                   AND NOT EXISTS (SELECT 1 FROM budget_transactions bt2
                                     JOIN financial_transactions ft ON ft.id = bt2.transaction_id
                                    WHERE bt2.budget_id = b.id AND ft.status <> 'PAID')
                """, p(companyId).addValue("t", transactionId)).stream().findFirst());
    }

    private static MapSqlParameterSource p(UUID companyId) {
        return new MapSqlParameterSource("c", companyId);
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> call) {
        TenantContext.setCompanyId(companyId);
        try {
            return call.get();
        } finally {
            TenantContext.clear();
        }
    }

    static BigDecimal cents(long cents) {
        return BigDecimal.valueOf(cents, 2);
    }
}
