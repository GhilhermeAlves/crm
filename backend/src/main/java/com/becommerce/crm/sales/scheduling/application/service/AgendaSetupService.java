package com.becommerce.crm.sales.scheduling.application.service;

import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.analytics.audit.domain.AuditAction;
import com.becommerce.crm.analytics.audit.domain.AuditModule;
import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.sales.scheduling.application.dto.AgendaSetupRequest;
import com.becommerce.crm.sales.scheduling.application.dto.AgendaSetupRequest.Period;
import com.becommerce.crm.sales.scheduling.application.dto.AgendaStatusResponse;
import com.becommerce.crm.sales.scheduling.application.dto.AgendaStatusResponse.Missing;
import com.becommerce.crm.sales.scheduling.application.port.out.AgendaStatusRepository;
import com.becommerce.crm.sales.scheduling.application.port.out.AppointmentTypeRepository;
import com.becommerce.crm.sales.scheduling.application.port.out.AvailabilityRepository;
import com.becommerce.crm.sales.scheduling.domain.AppointmentType;
import com.becommerce.crm.sales.scheduling.domain.AssignmentMode;
import com.becommerce.crm.sales.scheduling.domain.AvailabilityWindow;
import com.becommerce.crm.sales.scheduling.domain.LocationKind;
import com.becommerce.crm.sales.scheduling.domain.exception.SchedulingValidationException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Situação da agenda e assistente inicial. Pode ser repetido: completa o que existe, sem duplicar. */
@Service
public class AgendaSetupService {

    private static final Set<Integer> SLOT_INTERVALS = Set.of(5, 10, 15, 20);

    private final AgendaStatusRepository statusRepository;
    private final AppointmentTypeRepository types;
    private final AvailabilityRepository availability;
    private final InboxAgentRepository people;
    private final TenantAuditRecorder auditor;

    public AgendaSetupService(AgendaStatusRepository statusRepository, AppointmentTypeRepository types,
                              AvailabilityRepository availability, InboxAgentRepository people,
                              TenantAuditRecorder auditor) {
        this.statusRepository = statusRepository;
        this.types = types;
        this.availability = availability;
        this.people = people;
        this.auditor = auditor;
    }

    @Transactional(readOnly = true)
    public AgendaStatusResponse status(UUID companyId) {
        return inTenant(companyId, () -> currentStatus(companyId));
    }

    @Transactional
    public AgendaStatusResponse setup(UUID companyId, AgendaSetupRequest request) {
        return inTenant(companyId, () -> {
            List<Period> periods = validPeriods(request.periods());
            Set<UUID> team = people.findActive(companyId).stream().map(AgentOption::id).collect(Collectors.toSet());
            if (!team.containsAll(request.hostIds())) {
                throw new SchedulingValidationException("Uma das pessoas escolhidas não faz parte da equipe.");
            }

            AppointmentType type = saveType(companyId, request);
            for (UUID hostId : request.hostIds()) {
                // Quem já tem horário cadastrado continua com ele.
                if (availability.findWindowsByUserId(companyId, hostId).isEmpty()) {
                    availability.replaceWindows(companyId, hostId, windows(companyId, hostId, request, periods));
                }
            }
            auditor.record(companyId, AuditAction.UPDATE, AuditModule.SCHEDULING, "AppointmentType",
                    type.getId().toString(), "Agenda configurada pelo assistente: " + type.getName(), null, null);
            return currentStatus(companyId);
        });
    }

    private AgendaStatusResponse currentStatus(UUID companyId) {
        AgendaStatusRepository.Status status = statusRepository.find(companyId);
        List<Missing> missing = new ArrayList<>();
        if (!status.hasHosts()) {
            missing.add(Missing.PROFESSIONALS);
        }
        if (!status.hasTypes()) {
            missing.add(Missing.TYPES);
        }
        if (!status.hasHours()) {
            missing.add(Missing.HOURS);
        }
        return new AgendaStatusResponse(missing.isEmpty() || status.inUse(), missing);
    }

    private AppointmentType saveType(UUID companyId, AgendaSetupRequest request) {
        String name = request.typeName().trim();
        String slug = slug(name);
        AppointmentType existing = types.findByCompanyId(companyId).stream()
                .filter(t -> t.getSlug().equals(slug) || t.getName().equalsIgnoreCase(name))
                .findFirst().orElse(null);
        if (existing == null) {
            int minutes = request.durationMinutes();
            return types.save(AppointmentType.create(companyId, name, slug, null, minutes, 0, 0, 2, 60,
                    SLOT_INTERVALS.contains(minutes) ? minutes : 30, null, LocationKind.IN_PERSON, null,
                    AssignmentMode.ROUND_ROBIN, List.copyOf(request.hostIds())));
        }
        Set<UUID> hosts = new LinkedHashSet<>(existing.getHostIds());
        hosts.addAll(request.hostIds());
        existing.update(existing.getName(), existing.getSlug(), existing.getDescription(), request.durationMinutes(),
                existing.getBufferBeforeMinutes(), existing.getBufferAfterMinutes(), existing.getMinNoticeHours(),
                existing.getMaxDaysAhead(), existing.getSlotIntervalMinutes(), existing.getColor(),
                existing.getLocationKind(), existing.getLocationDetail(), existing.getAssignmentMode(),
                existing.isPublicBookingEnabled(), true, List.copyOf(hosts));
        return types.save(existing);
    }

    private static List<AvailabilityWindow> windows(UUID companyId, UUID hostId, AgendaSetupRequest request,
                                                    List<Period> periods) {
        return request.weekdays().stream().sorted()
                .flatMap(day -> periods.stream().map(period -> new AvailabilityWindow(UUID.randomUUID(), companyId,
                        hostId, DayOfWeek.of(day), period.start(), period.end())))
                .toList();
    }

    private static List<Period> validPeriods(List<Period> periods) {
        for (Period period : periods) {
            if (period.start() == null || period.end() == null || !period.end().isAfter(period.start())) {
                throw new SchedulingValidationException("O horário final deve ser depois do inicial.");
            }
        }
        List<Period> sorted = periods.stream().sorted(Comparator.comparing(Period::start)).toList();
        for (int i = 1; i < sorted.size(); i++) {
            if (sorted.get(i).start().isBefore(sorted.get(i - 1).end())) {
                throw new SchedulingValidationException("Os horários informados se sobrepõem.");
            }
        }
        return sorted;
    }

    private static String slug(String name) {
        String slug = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (slug.isEmpty()) {
            return "atendimento";
        }
        return slug.length() > 80 ? slug.substring(0, 80) : slug;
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
