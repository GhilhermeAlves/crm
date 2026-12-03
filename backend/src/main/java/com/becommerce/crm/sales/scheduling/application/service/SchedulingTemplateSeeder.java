package com.becommerce.crm.sales.scheduling.application.service;

import com.becommerce.crm.sales.scheduling.application.port.out.AppointmentTypeRepository;
import com.becommerce.crm.sales.scheduling.application.port.out.AvailabilityRepository;
import com.becommerce.crm.sales.scheduling.domain.AppointmentType;
import com.becommerce.crm.sales.scheduling.domain.AssignmentMode;
import com.becommerce.crm.sales.scheduling.domain.AvailabilityWindow;
import com.becommerce.crm.sales.scheduling.domain.LocationKind;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Agenda inicial da empresa nova: um tipo de consulta "Avaliação" com o criador
 * como profissional e, se ele ainda não tem, horário de trabalho seg–sex 8h–18h.
 * Sem isso o agente do WhatsApp não tem agenda e não consegue marcar horários.
 * Nunca sobrescreve o que a empresa já configurou.
 */
@Service
public class SchedulingTemplateSeeder {

    private static final Logger log = LoggerFactory.getLogger(SchedulingTemplateSeeder.class);

    static final String DEFAULT_TYPE_NAME = "Avaliação";
    static final String DEFAULT_TYPE_SLUG = "avaliacao";
    static final LocalTime WORK_START = LocalTime.of(8, 0);
    static final LocalTime WORK_END = LocalTime.of(18, 0);
    private static final List<DayOfWeek> WORK_DAYS = List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY);

    private final AppointmentTypeRepository typeRepository;
    private final AvailabilityRepository availabilityRepository;

    public SchedulingTemplateSeeder(AppointmentTypeRepository typeRepository,
                                    AvailabilityRepository availabilityRepository) {
        this.typeRepository = typeRepository;
        this.availabilityRepository = availabilityRepository;
    }

    /** Idempotente: só cria o que falta. Deve rodar com o TenantContext da empresa. */
    public void seedDefaults(UUID companyId, UUID hostUserId) {
        if (typeRepository.findByCompanyId(companyId).isEmpty()) {
            typeRepository.save(AppointmentType.create(companyId, DEFAULT_TYPE_NAME, DEFAULT_TYPE_SLUG,
                    "Primeira consulta de avaliação.", 30, 0, 0, 2, 60, 30, null,
                    LocationKind.IN_PERSON, null, AssignmentMode.ROUND_ROBIN, List.of(hostUserId)));
            log.info("Scheduling template seeded for company={}: tipo '{}'", companyId, DEFAULT_TYPE_NAME);
        }
        if (availabilityRepository.findWindowsByUserId(companyId, hostUserId).isEmpty()) {
            availabilityRepository.replaceWindows(companyId, hostUserId, WORK_DAYS.stream()
                    .map(day -> new AvailabilityWindow(UUID.randomUUID(), companyId, hostUserId, day,
                            WORK_START, WORK_END))
                    .toList());
            log.info("Scheduling template seeded for company={}: horário seg–sex {}–{} do usuário {}",
                    companyId, WORK_START, WORK_END, hostUserId);
        }
    }
}
