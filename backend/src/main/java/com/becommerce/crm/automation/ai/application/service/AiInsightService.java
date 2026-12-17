package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.dto.AiInsightResponse;
import com.becommerce.crm.automation.ai.application.port.output.AiInsightRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiQueueMetricsRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiQueueMetricsRepository.AiQueueMetrics;
import com.becommerce.crm.automation.ai.domain.AiInsight;
import com.becommerce.crm.automation.ai.domain.AiInsightNotFoundException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Insights proativos de operação (fila/SLA) do assistente. A cada leitura as
 * métricas são recalculadas e os insights são atualizados de forma idempotente
 * (um por tipo), preservando snooze/mute.
 *
 * <ul>
 *   <li>{@code QUEUE_WAITING}: clientes aguardando resposta, espera mais antiga e
 *       quantidade;</li>
 *   <li>{@code SLA_RESPONSE_TIME}: mediana do tempo até a 1ª resposta nos últimos
 *       30 dias.</li>
 * </ul>
 */
@Service
public class AiInsightService {

    static final String TYPE_QUEUE_WAITING = "QUEUE_WAITING";
    static final String TYPE_SLA_RESPONSE_TIME = "SLA_RESPONSE_TIME";

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final int SLA_WINDOW_DAYS = 30;
    private static final double SLA_WARNING_MINUTES = 15.0;
    private static final double SLA_CRITICAL_MINUTES = 45.0;
    private static final int WAITING_CRITICAL_COUNT = 5;
    private static final long WAITING_CRITICAL_MINUTES = 60;

    private final AiInsightRepository insights;
    private final AiQueueMetricsRepository metrics;

    public AiInsightService(AiInsightRepository insights, AiQueueMetricsRepository metrics) {
        this.insights = insights;
        this.metrics = metrics;
    }

    /** Recalcula e retorna os insights ativos (não resolvidos). */
    @Transactional
    public List<AiInsightResponse> list(UUID companyId) {
        try {
            TenantContext.setCompanyId(companyId);
            AiQueueMetrics current = metrics.load(companyId,
                    LocalDateTime.now(ZONE).minusDays(SLA_WINDOW_DAYS));
            upsertQueueWaiting(companyId, current);
            upsertSlaResponseTime(companyId, current);
            Instant now = Instant.now();
            return insights.findActive(companyId).stream()
                    .map(i -> AiInsightResponse.from(i, now))
                    .toList();
        } finally {
            TenantContext.clear();
        }
    }

    @Transactional
    public AiInsightResponse snooze(UUID companyId, UUID insightId, int hours) {
        try {
            TenantContext.setCompanyId(companyId);
            AiInsight existing = require(companyId, insightId);
            Instant now = Instant.now();
            AiInsight updated = new AiInsight(existing.id(), existing.companyId(), existing.type(),
                    existing.severity(), existing.title(), existing.description(), existing.actionLabel(),
                    existing.actionRoute(), existing.metadata(), AiInsight.STATUS_SNOOZED,
                    now.plus(Duration.ofHours(hours)), false, existing.createdAt(), now);
            return AiInsightResponse.from(insights.save(updated), now);
        } finally {
            TenantContext.clear();
        }
    }

    @Transactional
    public AiInsightResponse mute(UUID companyId, UUID insightId) {
        try {
            TenantContext.setCompanyId(companyId);
            AiInsight existing = require(companyId, insightId);
            Instant now = Instant.now();
            AiInsight updated = new AiInsight(existing.id(), existing.companyId(), existing.type(),
                    existing.severity(), existing.title(), existing.description(), existing.actionLabel(),
                    existing.actionRoute(), existing.metadata(), AiInsight.STATUS_MUTED,
                    existing.snoozedUntil(), true, existing.createdAt(), now);
            return AiInsightResponse.from(insights.save(updated), now);
        } finally {
            TenantContext.clear();
        }
    }

    private AiInsight require(UUID companyId, UUID insightId) {
        return insights.findById(companyId, insightId)
                .orElseThrow(() -> new AiInsightNotFoundException("Insight não encontrado ou sem acesso."));
    }

    private void upsertQueueWaiting(UUID companyId, AiQueueMetrics current) {
        long waiting = current.waitingCount();
        boolean active = waiting > 0;
        long oldestMinutes = oldestMinutes(current.oldestWaitingSince());

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("waitingCount", waiting);
        metadata.put("oldestWaitingMinutes", oldestMinutes);

        String severity = active ? severityFor(waiting, oldestMinutes) : "INFO";
        String title = active
                ? (waiting == 1 ? "1 cliente esperando resposta" : waiting + " clientes esperando resposta")
                : "Fila de atendimento em dia";
        String description = active
                ? "A espera mais antiga é de " + humanizeMinutes(oldestMinutes)
                        + ". Responda para não perder o cliente."
                : "Nenhum cliente aguardando resposta neste momento.";

        upsert(companyId, TYPE_QUEUE_WAITING, active, severity, title, description,
                "Ver fila", "/inbox", metadata);
    }

    private void upsertSlaResponseTime(UUID companyId, AiQueueMetrics current) {
        Double median = current.medianFirstResponseMinutes();
        boolean active = median != null && median > SLA_WARNING_MINUTES;

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("medianFirstResponseMinutes", median);
        metadata.put("windowDays", SLA_WINDOW_DAYS);

        String severity = !active ? "INFO"
                : (median >= SLA_CRITICAL_MINUTES ? "CRITICAL" : "WARNING");
        String title = active
                ? "Tempo até a 1ª resposta acima do ideal"
                : "Tempo até a 1ª resposta saudável";
        String description = median == null
                ? "Ainda não há dados de primeira resposta nos últimos " + SLA_WINDOW_DAYS + " dias."
                : "A mediana até a 1ª resposta nos últimos " + SLA_WINDOW_DAYS + " dias é de "
                        + humanizeMinutes(Math.round(median)) + ".";

        upsert(companyId, TYPE_SLA_RESPONSE_TIME, active, severity, title, description,
                "Ver atendimento", "/inbox", metadata);
    }

    private void upsert(UUID companyId, String type, boolean active, String severity, String title,
                        String description, String actionLabel, String actionRoute,
                        Map<String, Object> metadata) {
        Optional<AiInsight> latest = insights.findLatestByType(companyId, type);
        Instant now = Instant.now();
        if (!active) {
            latest.filter(i -> !AiInsight.STATUS_RESOLVED.equals(i.status()))
                    .ifPresent(i -> insights.save(new AiInsight(i.id(), companyId, i.type(), i.severity(),
                            i.title(), i.description(), i.actionLabel(), i.actionRoute(), i.metadata(),
                            AiInsight.STATUS_RESOLVED, i.snoozedUntil(), i.muted(), i.createdAt(), now)));
            return;
        }
        if (latest.isPresent()) {
            AiInsight base = latest.get();
            String status = AiInsight.STATUS_RESOLVED.equals(base.status())
                    ? AiInsight.STATUS_OPEN : base.status();
            insights.save(new AiInsight(base.id(), companyId, type, severity, title, description,
                    actionLabel, actionRoute, metadata, status, base.snoozedUntil(), base.muted(),
                    base.createdAt(), now));
        } else {
            insights.save(new AiInsight(UUID.randomUUID(), companyId, type, severity, title, description,
                    actionLabel, actionRoute, metadata, AiInsight.STATUS_OPEN, null, false, now, now));
        }
    }

    private static String severityFor(long waiting, long oldestMinutes) {
        if (waiting >= WAITING_CRITICAL_COUNT || oldestMinutes >= WAITING_CRITICAL_MINUTES) {
            return "CRITICAL";
        }
        return "WARNING";
    }

    private static long oldestMinutes(LocalDateTime oldest) {
        if (oldest == null) {
            return 0;
        }
        long minutes = Duration.between(oldest, LocalDateTime.now(ZONE)).toMinutes();
        return Math.max(0, minutes);
    }

    public static String humanizeMinutes(long minutes) {
        if (minutes < 1) {
            return "menos de 1 minuto";
        }
        if (minutes < 60) {
            return minutes + (minutes == 1 ? " minuto" : " minutos");
        }
        long hours = minutes / 60;
        long rest = minutes % 60;
        String h = hours + (hours == 1 ? " hora" : " horas");
        return rest == 0 ? h : h + " e " + rest + (rest == 1 ? " minuto" : " minutos");
    }
}
