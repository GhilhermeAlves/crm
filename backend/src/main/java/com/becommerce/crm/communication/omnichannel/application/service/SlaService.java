package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.sales.holiday.application.port.out.HolidayRepository;
import com.becommerce.crm.sales.holiday.domain.CompanyHoliday;
import com.becommerce.crm.sales.scheduling.application.service.HolidayPolicy;
import com.becommerce.crm.shared.calendar.BrazilianHolidays;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import com.becommerce.crm.communication.omnichannel.application.dto.SlaPolicyDto;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelQueueRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.SlaRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.SlaRepository.OpenTicket;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.SlaClock;
import com.becommerce.crm.communication.omnichannel.domain.SlaPolicy;
import com.becommerce.crm.communication.omnichannel.domain.WorkCalendar;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.MonthDay;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Prazos de resposta. O relógio de cada protocolo é acertado quando a conversa muda e
 * também pelo job, que cobre o que acontece sozinho (fim da espera, volta ao assistente)
 * e gera os avisos.
 */
@Service
public class SlaService {

    static final String FIRST_RESPONSE = "Tempo até responder";
    static final String RESOLUTION = "Tempo de atendimento";

    private final SlaRepository sla;
    private final OmnichannelQueueRepository queues;
    private final ConversationEventRepository events;
    private final HolidayRepository holidays;
    private final HolidayPolicy holidayPolicy;
    private final InboxRealtimePublisher realtime;

    public SlaService(SlaRepository sla, OmnichannelQueueRepository queues, ConversationEventRepository events,
                      HolidayRepository holidays, HolidayPolicy holidayPolicy, InboxRealtimePublisher realtime) {
        this.sla = sla;
        this.queues = queues;
        this.events = events;
        this.holidays = holidays;
        this.holidayPolicy = holidayPolicy;
        this.realtime = realtime;
    }

    /** Prazo que acabou de passar de nível; a equipe ainda precisa ser avisada. */
    public record Alert(UUID conversationId, UUID assigneeId, String customer, String target, boolean critical) {
    }

    @Transactional(readOnly = true)
    public List<SlaPolicyDto> list(UUID companyId) {
        return inTenant(companyId, () -> sla.findPolicies(companyId).stream().map(SlaPolicyDto::of).toList());
    }

    @Transactional
    public SlaPolicyDto save(UUID companyId, SlaPolicyDto request) {
        SlaPolicy policy = request.toPolicy();
        return inTenant(companyId, () -> {
            if (policy.queueId() != null && queues.findById(companyId, policy.queueId()).isEmpty()) {
                throw new OmnichannelNotFoundException(policy.queueId(), "Setor");
            }
            LocalDateTime now = LocalDateTime.now();
            sla.savePolicy(companyId, policy, now);
            recalculate(companyId, now);
            return SlaPolicyDto.of(policy);
        });
    }

    /** O setor volta a usar a política padrão. */
    @Transactional
    public void deleteQueuePolicy(UUID companyId, UUID queueId) {
        inTenant(companyId, () -> {
            if (!sla.deleteQueuePolicy(companyId, queueId)) {
                throw new OmnichannelNotFoundException(queueId, "Prazo do setor");
            }
            recalculate(companyId, LocalDateTime.now());
            return null;
        });
    }

    /**
     * Acerta o relógio da conversa que acabou de mudar. Usa o estado do domínio porque a
     * gravação pode ainda não ter chegado ao banco. Não gera avisos: isso é do job.
     */
    public void conversationChanged(Conversation c, LocalDateTime at) {
        Rules rules = rules(c.getCompanyId());
        if (rules == null) {
            return;
        }
        sla.findOpenTicket(c.getCompanyId(), c.getId(), at).ifPresent(t -> {
            OpenTicket current = new OpenTicket(t.id(), c.getId(), c.getQueueId(), c.getAssigneeId(), t.customer(),
                    !c.isInHumanMode(), c.getSnoozedUntil(), t.clock());
            SlaClock next = next(rules, current, at);
            keepLevels(c.getCompanyId(), current, next);
        });
    }

    /** Job: acerta todos os relógios, registra as mudanças de nível e devolve os avisos a enviar. */
    @Transactional
    public List<Alert> tick(UUID companyId, LocalDateTime now) {
        return inTenant(companyId, () -> {
            Rules rules = rules(companyId);
            if (rules == null) {
                return List.<Alert>of();
            }
            List<Alert> alerts = new ArrayList<>();
            for (OpenTicket ticket : sla.findOpenTickets(companyId, now)) {
                SlaClock before = ticket.clock();
                SlaClock after = next(rules, ticket, now);
                if (after.equals(before) || !sla.saveClock(companyId, ticket.id(), before, after)) {
                    continue;
                }
                SlaClock.Deadlines d = after.deadlines();
                boolean changed = raise(companyId, ticket, FIRST_RESPONSE, before.firstLevel(), after.firstLevel(),
                        d.firstAttentionAt(), d.firstCriticalAt(), alerts);
                changed |= raise(companyId, ticket, RESOLUTION, before.resolutionLevel(), after.resolutionLevel(),
                        d.resolutionAttentionAt(), d.resolutionCriticalAt(), alerts);
                if (changed) {
                    realtime.publish(companyId, ticket.conversationId(),
                            InboxRealtimePublisher.Change.CONVERSATION_UPDATED);
                }
            }
            return alerts;
        });
    }

    /** Registra cada nível atingido, na hora em que venceu; avisa só o mais alto. */
    private boolean raise(UUID companyId, OpenTicket ticket, String target, int from, int to,
                          LocalDateTime attentionAt, LocalDateTime criticalAt, List<Alert> alerts) {
        if (to <= from) {
            return false;
        }
        if (from < SlaClock.ATTENTION) {
            events.append(companyId, ticket.conversationId(), ConversationEventType.DEADLINE_ATTENTION, null, target,
                    attentionAt);
        }
        if (to == SlaClock.CRITICAL) {
            events.append(companyId, ticket.conversationId(), ConversationEventType.DEADLINE_CRITICAL, null, target,
                    criticalAt);
        }
        alerts.add(new Alert(ticket.conversationId(), ticket.assigneeId(), ticket.customer(), target,
                to == SlaClock.CRITICAL));
        return true;
    }

    /** Mudança de política: refaz os limites sem avisar; o job avisa no próximo ciclo. */
    private void recalculate(UUID companyId, LocalDateTime now) {
        Rules rules = rules(companyId);
        for (OpenTicket ticket : sla.findOpenTickets(companyId, now)) {
            SlaClock next = rules == null ? ticket.clock().withoutDeadlines() : next(rules, ticket, now);
            keepLevels(companyId, ticket, next);
        }
    }

    private void keepLevels(UUID companyId, OpenTicket ticket, SlaClock next) {
        SlaClock before = ticket.clock();
        SlaClock after = new SlaClock(next.openedAt(), next.firstRespondedAt(), next.pausedSince(),
                next.pausedSeconds(), next.deadlines(), before.firstLevel(), before.resolutionLevel());
        if (!after.equals(before)) {
            sla.saveClock(companyId, ticket.id(), before, after);
        }
    }

    private static SlaClock next(Rules rules, OpenTicket ticket, LocalDateTime now) {
        SlaPolicy policy = rules.policyFor(ticket.queueId());
        SlaClock clock = ticket.clock();
        if (policy == null || clock.openedAt().isBefore(rules.activeSince())) {
            return clock.withoutDeadlines();
        }
        LocalDateTime snoozedUntil = ticket.snoozedUntil();
        boolean snoozed = snoozedUntil != null && now.isBefore(snoozedUntil);
        boolean paused = snoozed || (ticket.withAssistant() && !policy.countWithAssistant());
        // Espera que venceu sozinha: a contagem voltou na hora marcada, não agora.
        LocalDateTime resumedAt = snoozedUntil != null && !snoozed && clock.pausedSince() != null
                && snoozedUntil.isAfter(clock.pausedSince()) ? snoozedUntil : now;
        return clock.advance(policy, rules.calendarFor(policy), paused, resumedAt, now);
    }

    /** Políticas da empresa; {@code null} quando nenhuma está ligada. */
    private Rules rules(UUID companyId) {
        List<SlaPolicy> policies = sla.findPolicies(companyId);
        if (policies.stream().noneMatch(SlaPolicy::enabled)) {
            return null;
        }
        Optional<LocalDateTime> since = sla.activeSince(companyId);
        boolean usesHolidays = policies.stream().anyMatch(p -> p.enabled() && p.businessHours());
        return new Rules(policies, since.orElseThrow(), usesHolidays ? holidayTest(companyId) : d -> false);
    }

    private Predicate<LocalDate> holidayTest(UUID companyId) {
        boolean openOnNational = holidayPolicy.openOnHolidays(companyId);
        Set<LocalDate> dates = new HashSet<>();
        Set<MonthDay> yearly = new HashSet<>();
        for (CompanyHoliday h : holidays.findByCompanyId(companyId)) {
            if (h.isBlocksSchedule()) {
                dates.add(h.getDate());
                if (h.isRecurringYearly()) {
                    yearly.add(MonthDay.from(h.getDate()));
                }
            }
        }
        return day -> dates.contains(day) || yearly.contains(MonthDay.from(day))
                || (!openOnNational && BrazilianHolidays.isHoliday(day));
    }

    private static final class Rules {

        private final Map<UUID, SlaPolicy> byQueue = new HashMap<>();
        private final Map<SlaPolicy, WorkCalendar> calendars = new HashMap<>();
        private final LocalDateTime activeSince;
        private final Predicate<LocalDate> holiday;

        Rules(List<SlaPolicy> policies, LocalDateTime activeSince, Predicate<LocalDate> holiday) {
            policies.forEach(p -> byQueue.put(p.queueId(), p));
            this.activeSince = activeSince;
            this.holiday = holiday;
        }

        LocalDateTime activeSince() {
            return activeSince;
        }

        /** A do setor, mesmo desligada (o setor pode dispensar prazo); senão, a padrão. */
        SlaPolicy policyFor(UUID queueId) {
            SlaPolicy policy = byQueue.containsKey(queueId) ? byQueue.get(queueId) : byQueue.get(null);
            return policy != null && policy.enabled() ? policy : null;
        }

        WorkCalendar calendarFor(SlaPolicy p) {
            return calendars.computeIfAbsent(Objects.requireNonNull(p), x -> !x.businessHours() ? WorkCalendar.ALWAYS
                    : WorkCalendar.of(x.workDays(), x.workStart(), x.workEnd(), holiday));
        }
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> action) {
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            TenantContext.clear();
        }
    }
}
