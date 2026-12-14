package com.becommerce.crm.sales.followup.application.service;

import com.becommerce.crm.sales.followup.application.dto.FollowUpRequest;
import com.becommerce.crm.sales.followup.application.port.in.FollowUpSequenceUseCase;
import com.becommerce.crm.sales.followup.application.port.in.FollowUpUseCase;
import com.becommerce.crm.sales.followup.domain.exception.FollowUpSequenceValidationException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Passos da sequência de follow-up (V208): cada passo espera {@code delayMinutes} depois do anterior
 * e envia {@code message}. Aplicar a sequência a uma conversa agenda um follow-up por passo.
 */
@Service
public class FollowUpSequenceStepService {

    public static final int MAX_STEPS = 20;

    public record Step(@Min(0) @Max(525600) int delayMinutes, @NotBlank @Size(max = 4000) String message) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final FollowUpSequenceUseCase sequences;
    private final FollowUpUseCase followUps;

    public FollowUpSequenceStepService(NamedParameterJdbcTemplate jdbc, FollowUpSequenceUseCase sequences,
                                       FollowUpUseCase followUps) {
        this.jdbc = jdbc;
        this.sequences = sequences;
        this.followUps = followUps;
    }

    @Transactional(readOnly = true)
    public List<Step> list(UUID companyId, UUID sequenceId) {
        sequences.get(companyId, sequenceId);
        return inTenant(companyId, () -> jdbc.query("""
                SELECT delay_minutes, message FROM followup_sequence_steps
                 WHERE company_id = :c AND sequence_id = :s ORDER BY position""",
                new MapSqlParameterSource("c", companyId).addValue("s", sequenceId),
                (rs, n) -> new Step(rs.getInt("delay_minutes"), rs.getString("message"))));
    }

    @Transactional
    public List<Step> replace(UUID companyId, UUID sequenceId, List<Step> steps) {
        sequences.get(companyId, sequenceId);
        if (steps != null && steps.size() > MAX_STEPS) {
            throw new FollowUpSequenceValidationException("A sequência pode ter no máximo " + MAX_STEPS + " passos.");
        }
        inTenant(companyId, () -> {
            MapSqlParameterSource p = new MapSqlParameterSource("c", companyId).addValue("s", sequenceId);
            jdbc.update("DELETE FROM followup_sequence_steps WHERE company_id = :c AND sequence_id = :s", p);
            int position = 1;
            for (Step step : steps == null ? List.<Step>of() : steps) {
                jdbc.update("""
                        INSERT INTO followup_sequence_steps (company_id, sequence_id, position, delay_minutes, message)
                        VALUES (:c, :s, :pos, :delay, :msg)""", new MapSqlParameterSource("c", companyId)
                        .addValue("s", sequenceId).addValue("pos", position++)
                        .addValue("delay", step.delayMinutes()).addValue("msg", step.message().strip()));
            }
            return null;
        });
        return list(companyId, sequenceId);
    }

    /** Agenda os passos na conversa; o atraso de cada um conta a partir do anterior. */
    @Transactional
    public int apply(UUID companyId, UUID sequenceId, UUID conversationId) {
        List<Step> steps = list(companyId, sequenceId);
        if (steps.isEmpty()) {
            throw new FollowUpSequenceValidationException("Inclua ao menos um passo na sequência.");
        }
        LocalDateTime at = LocalDateTime.now();
        for (Step step : steps) {
            at = at.plusMinutes(Math.max(step.delayMinutes(), 1));
            followUps.create(companyId, new FollowUpRequest(conversationId, step.message(), at, UUID.randomUUID(),
                    sequenceId));
        }
        return steps.size();
    }

    private static <T> T inTenant(UUID companyId, java.util.function.Supplier<T> call) {
        TenantContext.setCompanyId(companyId);
        try {
            return call.get();
        } finally {
            TenantContext.clear();
        }
    }
}
