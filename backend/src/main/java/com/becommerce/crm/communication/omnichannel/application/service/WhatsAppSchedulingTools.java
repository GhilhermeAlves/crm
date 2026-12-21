package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.communication.notification.application.dto.CreateNotificationRequest;
import com.becommerce.crm.communication.notification.application.port.input.NotificationUseCase;
import com.becommerce.crm.communication.notification.domain.NotificationType;
import com.becommerce.crm.identity.application.port.output.UserRepository;
import com.becommerce.crm.identity.domain.User;
import com.becommerce.crm.masterdata.contact.application.port.out.ContactRepository;
import com.becommerce.crm.masterdata.contact.domain.Contact;
import com.becommerce.crm.sales.scheduling.application.dto.AppointmentResponse;
import com.becommerce.crm.sales.scheduling.application.dto.CreateAppointmentRequest;
import com.becommerce.crm.sales.scheduling.application.dto.RescheduleRequest;
import com.becommerce.crm.sales.scheduling.application.dto.SlotResponse;
import com.becommerce.crm.sales.scheduling.application.port.in.AppointmentUseCase;
import com.becommerce.crm.sales.scheduling.application.port.out.AppointmentTypeRepository;
import com.becommerce.crm.sales.scheduling.application.service.HolidayPolicy;
import com.becommerce.crm.sales.scheduling.application.service.SlotService;
import com.becommerce.crm.sales.scheduling.domain.AppointmentSource;
import com.becommerce.crm.sales.scheduling.domain.AppointmentStatus;
import com.becommerce.crm.sales.scheduling.domain.AppointmentType;
import com.becommerce.crm.sales.scheduling.domain.exception.SchedulingNotFoundException;
import com.becommerce.crm.sales.scheduling.domain.exception.SchedulingValidationException;
import com.becommerce.crm.sales.scheduling.domain.exception.SlotUnavailableException;
import com.becommerce.crm.shared.calendar.BrazilianHolidays;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Ferramentas de agenda do agente de WhatsApp (tool calling): consultar
 * horários livres e agendar. A IA só oferece horários devolvidos pela agenda
 * real, e o agendamento revalida o horário (o banco ainda impede sobreposição
 * por profissional). Agendamentos ficam com origem {@link AppointmentSource#WHATSAPP}
 * e o profissional é avisado no sininho.
 */
@Service
public class WhatsAppSchedulingTools {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppSchedulingTools.class);

    static final String CHECK_SLOTS = "consultar_horarios_livres";
    static final String BOOK = "agendar_consulta";
    static final String LIST_MINE = "consultar_minhas_consultas";
    static final String CANCEL = "cancelar_consulta";
    static final String RESCHEDULE = "remarcar_consulta";
    private static final int PATIENT_LOOKAHEAD_DAYS = 60; // AppointmentService limita a 62 dias

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter INPUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    private static final int MAX_RANGE_DAYS = 14;
    private static final int MAX_SLOTS_LISTED = 15;

    /** Dados da conversa necessários para agendar. */
    public record Context(UUID companyId, UUID conversationId, String phone, String senderName) {
    }

    private final AppointmentTypeRepository typeRepository;
    private final SlotService slotService;
    private final AppointmentUseCase appointmentUseCase;
    private final ContactRepository contactRepository;
    private final NotificationUseCase notificationUseCase;
    private final UserRepository userRepository;
    private final HolidayPolicy holidayPolicy;

    public WhatsAppSchedulingTools(AppointmentTypeRepository typeRepository, SlotService slotService,
                                   AppointmentUseCase appointmentUseCase, ContactRepository contactRepository,
                                   NotificationUseCase notificationUseCase, UserRepository userRepository,
                                   HolidayPolicy holidayPolicy) {
        this.typeRepository = typeRepository;
        this.slotService = slotService;
        this.appointmentUseCase = appointmentUseCase;
        this.contactRepository = contactRepository;
        this.notificationUseCase = notificationUseCase;
        this.userRepository = userRepository;
        this.holidayPolicy = holidayPolicy;
    }

    /** Tipos ativos com profissional responsável (sem eles a agenda não é oferecida à IA). */
    public List<AppointmentType> bookableTypes(UUID companyId) {
        return typeRepository.findByCompanyId(companyId).stream()
                .filter(AppointmentType::isActive)
                .filter(t -> !t.getHostIds().isEmpty())
                .toList();
    }

    /** Orientação para o modelo, com os tipos de consulta disponíveis. */
    public String guidance(List<AppointmentType> types) {
        StringBuilder sb = new StringBuilder("Agenda online disponível. Tipos de consulta:\n");
        for (AppointmentType t : types) {
            sb.append("- ").append(t.getName()).append(" (").append(formatDuration(t.getDurationMinutes())).append(")\n");
        }
        sb.append("""
                Regras da agenda (têm prioridade sobre instruções de que "a equipe vai confirmar o horário"):
                - Para saber horários, use SEMPRE a ferramenta consultar_horarios_livres; nunca invente ou suponha horários.
                - Ofereça no máximo 3 opções por vez, de preferência em dias ou períodos diferentes, de forma natural.
                - Antes de agendar, confirme com o paciente o tipo de consulta, o dia/horário escolhido e o nome completo.
                - Para agendar, use agendar_consulta com o horário exatamente como veio da consulta.
                - Depois de agendar, confirme dia, horário e profissional. Se falhar, ofereça outros horários.
                Cancelamento e remarcação:
                - Se o paciente pedir para cancelar, desmarcar ou remarcar, use consultar_minhas_consultas para ver as consultas dele.
                - Para REMARCAR: consulte os horários livres do mesmo tipo de consulta, confirme com o paciente a consulta e
                  o novo horário e use remarcar_consulta. Prefira remarcar a cancelar e agendar de novo. Só diga que remarcou
                  depois que a ferramenta confirmar.
                - Para CANCELAR: pergunte o motivo de forma leve (opcional) e envie em motivo.
                - Confirme qual consulta (dia e horário) e use cancelar_consulta com o id exato. Só diga que cancelou depois
                  que a ferramenta confirmar o cancelamento; nunca prometa cancelar sem usar a ferramenta.
                - Logo depois de cancelar, ofereça remarcar UMA vez, já sugerindo horários de consultar_horarios_livres.
                - Se ele aceitar, agende normalmente. Se não quiser remarcar agora, agradeça com cordialidade, não insista e
                  use agendar_lembrete_remarcacao (se disponível) para retomar o contato em alguns dias.
                - Se cancelar_consulta falhar, aí sim transfira para a equipe.""");
        return sb.toString();
    }

    public List<AiProvider.ToolDefinition> definitions() {
        Map<String, Object> checkSchema = Map.of(
                "type", "object",
                "properties", Map.of(
                        "tipo_consulta", Map.of("type", "string", "description", "Nome do tipo de consulta"),
                        "data_inicial", Map.of("type", "string", "description", "Primeiro dia (AAAA-MM-DD); padrão: hoje"),
                        "data_final", Map.of("type", "string", "description", "Último dia (AAAA-MM-DD); padrão: 6 dias após a inicial"),
                        "periodo", Map.of("type", "string", "enum", List.of("manha", "tarde", "noite", "qualquer"))),
                "required", List.of("tipo_consulta"));
        Map<String, Object> bookSchema = Map.of(
                "type", "object",
                "properties", Map.of(
                        "tipo_consulta", Map.of("type", "string", "description", "Nome do tipo de consulta"),
                        "inicio", Map.of("type", "string", "description", "Início exato AAAA-MM-DDTHH:mm (horário de Brasília), como veio de consultar_horarios_livres"),
                        "nome_paciente", Map.of("type", "string", "description", "Nome completo do paciente"),
                        "observacao", Map.of("type", "string", "description", "Motivo ou observação (opcional)")),
                "required", List.of("tipo_consulta", "inicio", "nome_paciente"));
        Map<String, Object> listMineSchema = Map.of("type", "object", "properties", Map.of());
        Map<String, Object> cancelSchema = Map.of(
                "type", "object",
                "properties", Map.of(
                        "consulta_id", Map.of("type", "string", "description", "id exato vindo de consultar_minhas_consultas"),
                        "motivo", Map.of("type", "string", "description", "Motivo informado pelo paciente (opcional)")),
                "required", List.of("consulta_id"));
        Map<String, Object> rescheduleSchema = Map.of(
                "type", "object",
                "properties", Map.of(
                        "consulta_id", Map.of("type", "string", "description", "id exato vindo de consultar_minhas_consultas"),
                        "novo_inicio", Map.of("type", "string", "description",
                                "Novo início AAAA-MM-DDTHH:mm (horário de Brasília), como veio de consultar_horarios_livres")),
                "required", List.of("consulta_id", "novo_inicio"));
        return List.of(
                new AiProvider.ToolDefinition(LIST_MINE,
                        "Lista as próximas consultas marcadas deste paciente (deste número de WhatsApp), com o id de cada uma.",
                        listMineSchema),
                new AiProvider.ToolDefinition(CANCEL,
                        "Cancela uma consulta futura deste paciente. Use só depois de o paciente confirmar qual consulta.",
                        cancelSchema),
                new AiProvider.ToolDefinition(RESCHEDULE,
                        "Remarca uma consulta futura deste paciente para outro horário livre (mantém tipo, profissional "
                                + "e duração). Use só depois de o paciente confirmar a consulta e o novo horário.",
                        rescheduleSchema),
                new AiProvider.ToolDefinition(CHECK_SLOTS,
                        "Lista horários livres reais da agenda para um tipo de consulta em um intervalo de datas.", checkSchema),
                new AiProvider.ToolDefinition(BOOK,
                        "Agenda a consulta no horário escolhido pelo paciente (só horários vindos de consultar_horarios_livres).", bookSchema));
    }

    /** Executa a ferramenta e devolve o resultado em texto para o modelo. Nunca lança. */
    public String execute(Context ctx, AiProvider.ToolCall call) {
        try {
            return switch (call.name()) {
                case CHECK_SLOTS -> checkSlots(ctx, call.arguments());
                case BOOK -> book(ctx, call.arguments());
                case LIST_MINE -> listMine(ctx);
                case CANCEL -> cancel(ctx, call.arguments());
                case RESCHEDULE -> reschedule(ctx, call.arguments());
                default -> "Ferramenta desconhecida: " + call.name();
            };
        } catch (RuntimeException e) {
            log.warn("[WHATSAPP][AGENDA] falha na ferramenta {} (company={}): {}", call.name(), ctx.companyId(),
                    e.getMessage());
            return "Não foi possível acessar a agenda agora. Diga ao paciente que a equipe vai retornar para agendar.";
        } finally {
            // SlotService/AppointmentService limpam o TenantContext ao terminar.
            TenantContext.setCompanyId(ctx.companyId());
        }
    }

    private String checkSlots(Context ctx, Map<String, Object> args) {
        Optional<AppointmentType> type = findType(ctx.companyId(), str(args, "tipo_consulta"));
        if (type.isEmpty()) {
            return "Tipo de consulta não encontrado. Tipos disponíveis: " + typeNames(ctx.companyId());
        }
        LocalDate today = LocalDate.now(ZONE);
        LocalDate from = parseDate(str(args, "data_inicial")).filter(d -> !d.isBefore(today)).orElse(today);
        LocalDate to = parseDate(str(args, "data_final")).filter(d -> !d.isBefore(from)).orElse(from.plusDays(6));
        if (to.isAfter(from.plusDays(MAX_RANGE_DAYS))) {
            to = from.plusDays(MAX_RANGE_DAYS);
        }
        String period = Optional.ofNullable(str(args, "periodo")).orElse("qualquer");

        List<LocalDateTime> slots = slotService.getAvailableSlots(ctx.companyId(), type.get().getId(), from, to)
                .stream()
                .map(s -> LocalDateTime.ofInstant(s.start(), ZONE))
                .filter(start -> inPeriod(start, period))
                .toList();
        String holidays = holidayPolicy.openOnHolidays(ctx.companyId()) ? "" : holidayNote(from, to);
        if (slots.isEmpty()) {
            return "Sem horários livres para " + type.get().getName() + " entre " + br(from) + " e " + br(to)
                    + (period.equals("qualquer") ? "" : " no período da " + period)
                    + ". Sugira outro período ou outras datas." + holidays;
        }
        Map<LocalDate, List<String>> byDay = new LinkedHashMap<>();
        for (LocalDateTime start : slots.subList(0, Math.min(slots.size(), MAX_SLOTS_LISTED))) {
            byDay.computeIfAbsent(start.toLocalDate(), d -> new ArrayList<>()).add(start.format(INPUT));
        }
        StringBuilder sb = new StringBuilder("Horários livres para ").append(type.get().getName())
                .append(" (").append(formatDuration(type.get().getDurationMinutes())).append("):\n");
        byDay.forEach((day, starts) -> sb.append("- ").append(weekday(day)).append(" ").append(br(day)).append(": ")
                .append(String.join(", ", starts.stream().map(s -> s.substring(11)).toList()))
                .append("  [inicio para agendar: ").append(String.join(" | ", starts)).append("]\n"));
        if (slots.size() > MAX_SLOTS_LISTED) {
            sb.append("(há mais horários; refine por dia ou período se preciso)\n");
        }
        sb.append("Ofereça à pessoa no máximo 3 destes horários.");
        return sb.append(holidays).toString();
    }

    /** Feriados nacionais no período: o consultório não atende (sem horários nesses dias). */
    static String holidayNote(LocalDate from, LocalDate to) {
        List<BrazilianHolidays.Holiday> holidays = BrazilianHolidays.between(from, to);
        if (holidays.isEmpty()) {
            return "";
        }
        return "\nFeriados no período (sem atendimento): " + String.join(", ", holidays.stream()
                .map(h -> weekday(h.date()) + " " + br(h.date()) + " (" + h.name() + ")").toList()) + ".";
    }

    private String book(Context ctx, Map<String, Object> args) {
        Optional<AppointmentType> typeOpt = findType(ctx.companyId(), str(args, "tipo_consulta"));
        if (typeOpt.isEmpty()) {
            return "Tipo de consulta não encontrado. Tipos disponíveis: " + typeNames(ctx.companyId());
        }
        AppointmentType type = typeOpt.get();
        LocalDateTime localStart;
        try {
            localStart = LocalDateTime.parse(String.valueOf(str(args, "inicio")).trim(), INPUT);
        } catch (DateTimeParseException | NullPointerException e) {
            return "Horário inválido; use o formato AAAA-MM-DDTHH:mm vindo de consultar_horarios_livres.";
        }
        String patientName = Optional.ofNullable(str(args, "nome_paciente"))
                .orElse(ctx.senderName() != null ? ctx.senderName() : "Paciente");
        Instant start = localStart.atZone(ZONE).toInstant();
        Instant end = start.plusSeconds(type.getDurationMinutes() * 60L);

        // Revalida contra a agenda real (antecedência mínima, buffers, bloqueios).
        boolean stillFree = slotService.getAvailableSlots(ctx.companyId(), type.getId(),
                        localStart.toLocalDate(), localStart.toLocalDate()).stream()
                .map(SlotResponse::start)
                .anyMatch(start::equals);
        TenantContext.setCompanyId(ctx.companyId());
        if (!stillFree) {
            return "Esse horário não está mais disponível. Consulte os horários livres novamente e ofereça outras opções.";
        }

        UUID contactId = findContactId(ctx.companyId(), ctx.phone());
        String notes = "Agendado pelo assistente do WhatsApp. Telefone: " + formatPhone(ctx.phone())
                + Optional.ofNullable(str(args, "observacao")).map(o -> ". Observação: " + o).orElse("");
        String title = type.getName() + " — " + patientName;

        for (UUID hostId : type.getHostIds()) {
            try {
                AppointmentResponse created = appointmentUseCase.create(ctx.companyId(),
                        new CreateAppointmentRequest(type.getId(), hostId, contactId, null, title, start, end,
                                type.getLocationKind(), type.getLocationDetail(), notes, false, null, null, null, null, null),
                        null, AppointmentSource.WHATSAPP);
                TenantContext.setCompanyId(ctx.companyId());
                String hostName = hostName(hostId);
                notifyHost(ctx.companyId(), hostId, created.id(), type.getName(), patientName, localStart, ctx.phone());
                log.info("[WHATSAPP][AGENDA] company={} conversation={} agendamento {} criado",
                        ctx.companyId(), ctx.conversationId(), created.id());
                return "Agendado com sucesso: " + type.getName() + " em " + weekday(localStart.toLocalDate()) + ", "
                        + br(localStart.toLocalDate()) + " às " + localStart.format(DateTimeFormatter.ofPattern("HH:mm"))
                        + (hostName != null ? " com " + hostName : "") + ", para " + patientName + ".";
            } catch (SlotUnavailableException | SchedulingValidationException | DataIntegrityViolationException e) {
                TenantContext.setCompanyId(ctx.companyId());
                // Profissional ocupado nesse horário: tenta o próximo responsável do tipo.
            } catch (SchedulingNotFoundException e) {
                TenantContext.setCompanyId(ctx.companyId());
                break;
            }
        }
        return "Esse horário acabou de ser ocupado. Consulte os horários livres novamente e ofereça outras opções.";
    }

    private String listMine(Context ctx) {
        List<AppointmentResponse> mine = patientAppointments(ctx);
        if (mine.isEmpty()) {
            return "Não há consultas futuras marcadas para este número de WhatsApp.";
        }
        StringBuilder sb = new StringBuilder("Próximas consultas deste paciente:\n");
        for (AppointmentResponse a : mine) {
            LocalDateTime start = LocalDateTime.ofInstant(a.startAt(), ZONE);
            String hostName = hostName(a.hostId());
            sb.append("- ").append(a.title()).append(": ").append(weekday(start.toLocalDate())).append(" ")
                    .append(br(start.toLocalDate())).append(" às ").append(start.format(DateTimeFormatter.ofPattern("HH:mm")))
                    .append(hostName != null ? " com " + hostName : "")
                    .append(" [consulta_id: ").append(a.id()).append("]\n");
        }
        return sb.toString();
    }

    private String cancel(Context ctx, Map<String, Object> args) {
        UUID appointmentId;
        try {
            appointmentId = UUID.fromString(String.valueOf(str(args, "consulta_id")).trim());
        } catch (IllegalArgumentException e) {
            return "consulta_id inválido; use o id exato vindo de consultar_minhas_consultas.";
        }
        // Só cancela consulta futura deste próprio paciente (nunca de outra pessoa).
        Optional<AppointmentResponse> target = patientAppointments(ctx).stream()
                .filter(a -> a.id().equals(appointmentId))
                .findFirst();
        if (target.isEmpty()) {
            return "Essa consulta não foi encontrada entre as próximas consultas deste paciente. "
                    + "Use consultar_minhas_consultas e confirme com o paciente.";
        }
        String reason = str(args, "motivo");
        AppointmentResponse canceled = appointmentUseCase.cancel(ctx.companyId(), appointmentId,
                reason != null && !reason.isBlank() ? "WhatsApp: " + reason.trim() : "Cancelado pelo paciente via WhatsApp");
        TenantContext.setCompanyId(ctx.companyId());
        LocalDateTime start = LocalDateTime.ofInstant(canceled.startAt(), ZONE);
        notifyHostCanceled(ctx.companyId(), canceled.hostId(), canceled.id(), canceled.title(), start, ctx.phone(),
                str(args, "motivo"));
        log.info("[WHATSAPP][AGENDA] company={} conversation={} agendamento {} cancelado pelo paciente",
                ctx.companyId(), ctx.conversationId(), canceled.id());
        return "Cancelado com sucesso: " + canceled.title() + " de " + weekday(start.toLocalDate()) + ", "
                + br(start.toLocalDate()) + " às " + start.format(DateTimeFormatter.ofPattern("HH:mm"))
                + ". Agora ofereça remarcar uma vez, sugerindo horários livres.";
    }

    private String reschedule(Context ctx, Map<String, Object> args) {
        UUID appointmentId;
        try {
            appointmentId = UUID.fromString(String.valueOf(str(args, "consulta_id")).trim());
        } catch (IllegalArgumentException e) {
            return "consulta_id inválido; use o id exato vindo de consultar_minhas_consultas.";
        }
        LocalDateTime localStart;
        try {
            localStart = LocalDateTime.parse(String.valueOf(str(args, "novo_inicio")).trim(), INPUT);
        } catch (DateTimeParseException e) {
            return "Horário inválido; use o formato AAAA-MM-DDTHH:mm vindo de consultar_horarios_livres.";
        }
        // Só remarca consulta futura deste próprio paciente (nunca de outra pessoa).
        Optional<AppointmentResponse> target = patientAppointments(ctx).stream()
                .filter(a -> a.id().equals(appointmentId))
                .findFirst();
        if (target.isEmpty()) {
            return "Essa consulta não foi encontrada entre as próximas consultas deste paciente. "
                    + "Use consultar_minhas_consultas e confirme com o paciente.";
        }
        AppointmentResponse current = target.get();
        Instant start = localStart.atZone(ZONE).toInstant();
        if (!start.isAfter(Instant.now())) {
            return "O novo horário precisa ser no futuro. Consulte os horários livres e ofereça opções.";
        }
        Instant end = start.plus(java.time.Duration.between(current.startAt(), current.endAt()));

        // Revalida contra a agenda real do tipo de consulta (antecedência, buffers, bloqueios).
        if (current.appointmentTypeId() != null) {
            boolean free = slotService.getAvailableSlots(ctx.companyId(), current.appointmentTypeId(),
                            localStart.toLocalDate(), localStart.toLocalDate()).stream()
                    .map(SlotResponse::start)
                    .anyMatch(start::equals);
            TenantContext.setCompanyId(ctx.companyId());
            if (!free) {
                return UNAVAILABLE_FOR_RESCHEDULE;
            }
        }

        AppointmentResponse moved;
        try {
            moved = appointmentUseCase.reschedule(ctx.companyId(), appointmentId,
                    new RescheduleRequest(start, end, false));
        } catch (SlotUnavailableException | SchedulingValidationException | DataIntegrityViolationException e) {
            TenantContext.setCompanyId(ctx.companyId());
            return UNAVAILABLE_FOR_RESCHEDULE;
        }
        TenantContext.setCompanyId(ctx.companyId());
        LocalDateTime previous = LocalDateTime.ofInstant(current.startAt(), ZONE);
        notifyHostRescheduled(ctx.companyId(), moved.hostId(), moved.id(), moved.title(), previous, localStart,
                ctx.phone());
        log.info("[WHATSAPP][AGENDA] company={} conversation={} agendamento {} remarcado pelo paciente",
                ctx.companyId(), ctx.conversationId(), moved.id());
        String hostName = hostName(moved.hostId());
        return "Remarcado com sucesso: " + moved.title() + " para " + weekday(localStart.toLocalDate()) + ", "
                + br(localStart.toLocalDate()) + " às " + localStart.format(DateTimeFormatter.ofPattern("HH:mm"))
                + (hostName != null ? " com " + hostName : "") + ".";
    }

    private static final String UNAVAILABLE_FOR_RESCHEDULE =
            "Esse horário não está disponível. Consulte os horários livres novamente e ofereça outras opções.";

    private void notifyHostRescheduled(UUID companyId, UUID hostId, UUID appointmentId, String title,
                                       LocalDateTime from, LocalDateTime to, String phone) {
        DateTimeFormatter hour = DateTimeFormatter.ofPattern("HH:mm");
        try {
            notificationUseCase.create(companyId, new CreateNotificationRequest(hostId, NotificationType.INFO,
                    "Consulta remarcada pelo WhatsApp",
                    title + " · de " + br(from.toLocalDate()) + " " + from.format(hour) + " para "
                            + weekday(to.toLocalDate()) + " " + br(to.toLocalDate()) + " às " + to.format(hour)
                            + " · " + formatPhone(phone),
                    "{\"appointmentId\":\"" + appointmentId + "\"}"), new UUID(0L, 0L));
        } catch (RuntimeException e) {
            log.warn("[WHATSAPP][AGENDA] falha ao notificar remarcação (company={}): {}", companyId, e.getMessage());
        } finally {
            TenantContext.setCompanyId(companyId);
        }
    }

    /**
     * Consultas futuras ativas do paciente da conversa: pelo contato vinculado ao
     * telefone ou, sem contato, pelas agendadas pelo WhatsApp com este telefone nas notas.
     */
    private List<AppointmentResponse> patientAppointments(Context ctx) {
        if (ctx.phone() == null) {
            return List.of();
        }
        UUID contactId = findContactId(ctx.companyId(), ctx.phone());
        List<String> phoneMarks = com.becommerce.crm.communication.omnichannel.domain.IgnoredContact
                .phoneVariants(ctx.phone()).stream()
                .map(v -> "Telefone: " + formatPhone(v))
                .toList();
        Instant now = Instant.now();
        List<AppointmentResponse> all = appointmentUseCase.list(ctx.companyId(), now,
                now.plus(java.time.Duration.ofDays(PATIENT_LOOKAHEAD_DAYS)), null);
        TenantContext.setCompanyId(ctx.companyId());
        return all.stream()
                .filter(a -> a.status() == AppointmentStatus.SCHEDULED || a.status() == AppointmentStatus.CONFIRMED)
                .filter(a -> (contactId != null && contactId.equals(a.contactId()))
                        || (a.source() == AppointmentSource.WHATSAPP && a.notes() != null
                        && phoneMarks.stream().anyMatch(a.notes()::contains)))
                .sorted(java.util.Comparator.comparing(AppointmentResponse::startAt))
                .toList();
    }

    private void notifyHostCanceled(UUID companyId, UUID hostId, UUID appointmentId, String title,
                                    LocalDateTime start, String phone, String reason) {
        try {
            notificationUseCase.create(companyId, new CreateNotificationRequest(hostId, NotificationType.INFO,
                    "Consulta cancelada pelo WhatsApp",
                    title + " · " + weekday(start.toLocalDate()) + " " + br(start.toLocalDate()) + " às "
                            + start.format(DateTimeFormatter.ofPattern("HH:mm")) + " · " + formatPhone(phone)
                            + (reason != null ? " · Motivo: " + reason : ""),
                    "{\"appointmentId\":\"" + appointmentId + "\"}"), new UUID(0L, 0L));
        } catch (RuntimeException e) {
            log.warn("[WHATSAPP][AGENDA] falha ao notificar cancelamento (company={}): {}", companyId, e.getMessage());
        } finally {
            TenantContext.setCompanyId(companyId);
        }
    }

    private void notifyHost(UUID companyId, UUID hostId, UUID appointmentId, String typeName, String patient,
                            LocalDateTime start, String phone) {
        try {
            notificationUseCase.create(companyId, new CreateNotificationRequest(hostId, NotificationType.INFO,
                    "Nova consulta agendada pelo WhatsApp",
                    typeName + " — " + patient + " · " + weekday(start.toLocalDate()) + " " + br(start.toLocalDate())
                            + " às " + start.format(DateTimeFormatter.ofPattern("HH:mm")) + " · " + formatPhone(phone),
                    "{\"appointmentId\":\"" + appointmentId + "\"}"), new UUID(0L, 0L));
        } catch (RuntimeException e) {
            log.warn("[WHATSAPP][AGENDA] falha ao notificar profissional (company={}): {}", companyId, e.getMessage());
        } finally {
            TenantContext.setCompanyId(companyId);
        }
    }

    private Optional<AppointmentType> findType(UUID companyId, String requested) {
        List<AppointmentType> types = bookableTypes(companyId);
        if (types.size() == 1 && (requested == null || requested.isBlank())) {
            return Optional.of(types.get(0));
        }
        String wanted = normalize(requested);
        if (wanted.isEmpty()) {
            return Optional.empty();
        }
        return types.stream().filter(t -> normalize(t.getName()).equals(wanted)).findFirst()
                .or(() -> types.stream().filter(t -> normalize(t.getName()).contains(wanted)
                        || wanted.contains(normalize(t.getName()))).findFirst());
    }

    private String typeNames(UUID companyId) {
        return String.join(", ", bookableTypes(companyId).stream().map(AppointmentType::getName).toList());
    }

    private UUID findContactId(UUID companyId, String phone) {
        if (phone == null) {
            return null;
        }
        List<String> candidates = new ArrayList<>();
        for (String variant : com.becommerce.crm.communication.omnichannel.domain.IgnoredContact.phoneVariants(phone)) {
            candidates.add(variant);
            candidates.add("+" + variant);
        }
        for (String candidate : candidates) {
            Optional<Contact> contact = contactRepository.findByCompanyIdAndPhone(companyId, candidate);
            if (contact.isPresent()) {
                return contact.get().getId();
            }
        }
        return null;
    }

    private String hostName(UUID hostId) {
        return userRepository.findById(hostId).map(User::getName).filter(n -> !n.isBlank()).orElse(null);
    }

    static boolean inPeriod(LocalDateTime start, String period) {
        int hour = start.getHour();
        return switch (normalize(period)) {
            case "manha" -> hour < 12;
            case "tarde" -> hour >= 12 && hour < 18;
            case "noite" -> hour >= 18;
            default -> true;
        };
    }

    static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).trim();
    }

    private static Optional<LocalDate> parseDate(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(value.trim().substring(0, Math.min(10, value.trim().length()))));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    private static String str(Map<String, Object> args, String key) {
        Object v = args == null ? null : args.get(key);
        return v == null || String.valueOf(v).isBlank() ? null : String.valueOf(v);
    }

    private static String weekday(LocalDate day) {
        return day.getDayOfWeek().getDisplayName(TextStyle.FULL, PT_BR);
    }

    private static String br(LocalDate day) {
        return day.format(DateTimeFormatter.ofPattern("dd/MM"));
    }

    static String formatDuration(int minutes) {
        int h = minutes / 60;
        int m = minutes % 60;
        if (h == 0) {
            return m + " min";
        }
        return m == 0 ? h + "h" : h + "h" + String.format("%02d", m);
    }

    private static String formatPhone(String digits) {
        if (digits != null && digits.matches("55\\d{10,11}")) {
            String local = digits.substring(4);
            int split = local.length() - 4;
            return "+55 (" + digits.substring(2, 4) + ") " + local.substring(0, split) + "-" + local.substring(split);
        }
        return digits == null ? "" : "+" + digits;
    }
}
