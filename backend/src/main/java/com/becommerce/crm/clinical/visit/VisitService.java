package com.becommerce.crm.clinical.visit;

import com.becommerce.crm.clinical.procedure.application.dto.CompleteProcedureRequest;
import com.becommerce.crm.clinical.procedure.application.dto.PatientProcedureRequest;
import com.becommerce.crm.clinical.procedure.application.dto.PatientProcedureResponse;
import com.becommerce.crm.clinical.procedure.application.port.in.PatientProcedureUseCase;
import com.becommerce.crm.clinical.procedure.domain.Dentition;
import com.becommerce.crm.clinical.procedure.domain.ProcedureState;
import com.becommerce.crm.clinical.trichology.application.dto.TrichologyDtos.AssessmentDetail;
import com.becommerce.crm.clinical.trichology.application.dto.TrichologyDtos.OpenAssessmentRequest;
import com.becommerce.crm.clinical.trichology.application.service.AssessmentAnamnesisLinks;
import com.becommerce.crm.clinical.trichology.application.service.AssessmentService;
import com.becommerce.crm.sales.scheduling.application.dto.AppointmentResponse;
import com.becommerce.crm.sales.scheduling.application.dto.ProcedureRef;
import com.becommerce.crm.sales.scheduling.application.port.in.AppointmentUseCase;
import com.becommerce.crm.sales.scheduling.domain.AppointmentStatus;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * O que a consulta vira (spec parte 2): avaliação/reavaliação tricológica (abre o exame ligado
 * ao agendamento) ou sessão (dá baixa nos procedimentos do agendamento e conclui a consulta).
 */
@Service
public class VisitService {

    static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    public enum Suggestion { ASSESSMENT, REASSESSMENT, SESSION }

    public record VisitView(UUID appointmentId, UUID contactId, String status, Suggestion suggestion,
                            UUID assessmentId, UUID previousAssessmentId, List<ProcedureRef> procedures,
                            List<UUID> assessmentItemIds) {
    }

    public record SessionResult(List<String> completed, List<String> created, boolean appointmentCompleted) {
    }

    private final AppointmentUseCase appointments;
    private final PatientProcedureUseCase procedures;
    private final AssessmentService assessments;
    private final AssessmentAnamnesisLinks links;
    private final JdbcTemplate jdbc;

    public VisitService(AppointmentUseCase appointments, PatientProcedureUseCase procedures,
                        AssessmentService assessments, AssessmentAnamnesisLinks links, JdbcTemplate jdbc) {
        this.appointments = appointments;
        this.procedures = procedures;
        this.assessments = assessments;
        this.links = links;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public VisitView view(UUID companyId, UUID appointmentId) {
        AppointmentResponse a = appointments.getById(companyId, appointmentId);
        return inTenant(companyId, () -> {
            Set<UUID> flagged = new HashSet<>(assessmentItems(companyId));
            UUID assessmentId = links.assessmentOfAppointment(companyId, appointmentId).orElse(null);
            UUID previous = a.contactId() == null ? null : links.latestPublished(companyId, a.contactId()).orElse(null);
            List<ProcedureRef> refs = a.procedures() == null ? List.of() : a.procedures();
            boolean opens = refs.stream().anyMatch(r -> flagged.contains(r.id()));
            Suggestion suggestion = opens ? (previous == null ? Suggestion.ASSESSMENT : Suggestion.REASSESSMENT)
                    : Suggestion.SESSION;
            return new VisitView(a.id(), a.contactId(), a.status().name(), suggestion, assessmentId, previous, refs,
                    List.copyOf(flagged));
        });
    }

    /** Abre (ou devolve) o exame da consulta; reavaliação aponta o último exame publicado. */
    @Transactional
    public AssessmentDetail startAssessment(UUID companyId, UUID appointmentId, boolean consentGiven, UUID userId,
                                            boolean canCreateFinance) {
        AppointmentResponse a = appointments.getById(companyId, appointmentId);
        if (a.contactId() == null) {
            throw new com.becommerce.crm.sales.scheduling.domain.exception.SchedulingValidationException("Este agendamento não tem paciente.");
        }
        Optional<UUID> existing = inTenant(companyId, () -> links.assessmentOfAppointment(companyId, appointmentId));
        if (existing.isPresent()) {
            return assessments.get(companyId, a.contactId(), existing.get());
        }
        UUID previous = inTenant(companyId, () -> links.latestPublished(companyId, a.contactId()).orElse(null));
        AssessmentDetail opened = assessments.open(companyId, a.contactId(),
                new OpenAssessmentRequest(null, consentGiven, null), userId);
        inTenant(companyId, () -> {
            links.linkVisit(companyId, opened.id(), appointmentId, previous);
            return null;
        });
        // A consulta de avaliação é atendida aqui: fica realizada e gera o lançamento a receber.
        // Concluída, a agenda não oferece "Registrar sessão" e a consulta não é cobrada duas vezes.
        realize(companyId, a, userId, canCreateFinance, new ArrayList<>(), new ArrayList<>());
        if (a.status() != AppointmentStatus.COMPLETED && a.status() != AppointmentStatus.CANCELED) {
            appointments.changeStatus(companyId, appointmentId, AppointmentStatus.COMPLETED);
        }
        return assessments.get(companyId, a.contactId(), opened.id());
    }

    /**
     * Sessão: cada procedimento do agendamento usa o "a realizar" do paciente com o mesmo item
     * (o mais antigo) e marca como realizado; sem ele, cria um já realizado com o preço do catálogo
     * e o lançamento a receber (ex.: a consulta do dia, que não vem de orçamento).
     */
    @Transactional
    public SessionResult registerSession(UUID companyId, UUID appointmentId, UUID userId, boolean canCreateFinance) {
        AppointmentResponse a = appointments.getById(companyId, appointmentId);
        if (a.contactId() == null) {
            throw new com.becommerce.crm.sales.scheduling.domain.exception.SchedulingValidationException("Este agendamento não tem paciente.");
        }
        List<ProcedureRef> refs = a.procedures() == null ? List.of() : a.procedures();
        if (refs.isEmpty()) {
            throw new com.becommerce.crm.sales.scheduling.domain.exception.SchedulingValidationException("Inclua os procedimentos da sessão no agendamento antes de registrar.");
        }
        List<String> completed = new ArrayList<>();
        List<String> created = new ArrayList<>();
        realize(companyId, a, userId, canCreateFinance, completed, created);
        boolean done = false;
        if (a.status() != AppointmentStatus.COMPLETED && a.status() != AppointmentStatus.CANCELED) {
            appointments.changeStatus(companyId, appointmentId, AppointmentStatus.COMPLETED);
            done = true;
        }
        return new SessionResult(completed, created, done || a.status() == AppointmentStatus.COMPLETED);
    }

    /** Dá baixa nos procedimentos do agendamento (usa o "a realizar" ou cria um realizado com preço do catálogo). */
    private void realize(UUID companyId, AppointmentResponse a, UUID userId, boolean canCreateFinance,
                         List<String> completed, List<String> created) {
        LocalDate today = a.startAt() == null ? LocalDate.now(ZONE) : a.startAt().atZone(ZONE).toLocalDate();
        List<PatientProcedureResponse> all = procedures.list(companyId, a.contactId(), null, null, null);
        List<PatientProcedureResponse> planned = new ArrayList<>(all.stream()
                .filter(p -> p.state() == ProcedureState.PLANNED).toList());
        planned.sort(Comparator.comparing(PatientProcedureResponse::createdAt,
                Comparator.nullsLast(Comparator.naturalOrder())));
        for (ProcedureRef ref : a.procedures() == null ? List.<ProcedureRef>of() : a.procedures()) {
            Optional<PatientProcedureResponse> match = planned.stream()
                    .filter(p -> ref.id().equals(p.catalogItemId())).findFirst();
            if (match.isPresent()) {
                PatientProcedureResponse p = match.get();
                planned.remove(p);
                // Procedimento de orçamento aprovado já é cobrado pelo orçamento: não gera outro lançamento.
                boolean generate = p.generateTransactionOnDone() && !approvedBudget(p);
                procedures.complete(companyId, a.contactId(), p.id(),
                        new CompleteProcedureRequest(today, a.hostId(), generate, today),
                        userId, canCreateFinance);
                completed.add(ref.name());
                continue;
            }
            // Já registrado neste dia (sessão repetida, ou exame + sessão na mesma consulta): não duplica.
            boolean alreadyDone = all.stream().anyMatch(p -> ref.id().equals(p.catalogItemId())
                    && p.state() == ProcedureState.DONE && today.equals(p.performedAt()));
            if (alreadyDone) {
                completed.add(ref.name());
                continue;
            }
            // Item já vendido em orçamento aprovado (o lançamento veio do orçamento): registra a sessão
            // sem lançar o preço de catálogo de novo.
            boolean coveredByBudget = all.stream().anyMatch(p -> ref.id().equals(p.catalogItemId())
                    && approvedBudget(p));
            long price = inTenant(companyId, () -> priceCents(companyId, ref.id()));
            boolean charge = price > 0 && canCreateFinance && !coveredByBudget;
            procedures.create(companyId, a.contactId(), new PatientProcedureRequest(ref.id(), ProcedureState.DONE,
                    Dentition.PERMANENT, coveredByBudget ? 0L : price, a.hostId(), "Sessão registrada pela agenda.",
                    today, List.of(), charge, null), userId, canCreateFinance);
            created.add(ref.name());
        }
    }

    private static boolean approvedBudget(PatientProcedureResponse p) {
        return p.budget() != null && p.budget().status()
                == com.becommerce.crm.clinical.budget.domain.BudgetStatus.APPROVED;
    }

    // ------------------------------------------------------------ catálogo

    @Transactional(readOnly = true)
    public List<UUID> assessmentItemIds(UUID companyId) {
        return inTenant(companyId, () -> assessmentItems(companyId));
    }

    @Transactional
    public List<UUID> setOpensAssessment(UUID companyId, UUID itemId, boolean value) {
        return inTenant(companyId, () -> {
            int n = jdbc.update("UPDATE catalog_items SET opens_assessment = ? WHERE company_id = ? AND id = ?",
                    value, companyId, itemId);
            if (n == 0) {
                throw new com.becommerce.crm.sales.scheduling.domain.exception.SchedulingValidationException("Item do catálogo não encontrado.");
            }
            return assessmentItems(companyId);
        });
    }

    private List<UUID> assessmentItems(UUID companyId) {
        return jdbc.queryForList("SELECT id FROM catalog_items WHERE company_id = ? AND opens_assessment",
                UUID.class, companyId);
    }

    private long priceCents(UUID companyId, UUID itemId) {
        List<BigDecimal> prices = jdbc.queryForList("SELECT price FROM catalog_items WHERE company_id = ? AND id = ?",
                BigDecimal.class, companyId, itemId);
        BigDecimal price = prices.isEmpty() ? null : prices.get(0);
        return price == null ? 0L : price.movePointRight(2).longValue();
    }

    /** Os casos de uso chamados limpam o TenantContext; as consultas próprias precisam dele (RLS). */
    private static <T> T inTenant(UUID companyId, Supplier<T> call) {
        TenantContext.setCompanyId(companyId);
        try {
            return call.get();
        } finally {
            TenantContext.clear();
        }
    }
}
