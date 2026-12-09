package com.becommerce.crm.clinical.visit;

import com.becommerce.crm.clinical.trichology.application.dto.TrichologyDtos.AssessmentDetail;
import com.becommerce.crm.clinical.visit.VisitService.SessionResult;
import com.becommerce.crm.clinical.visit.VisitService.VisitView;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Consulta → avaliação/reavaliação tricológica ou sessão de procedimentos. */
@RestController
public class VisitController {

    private static final String OWN = "Você só pode acessar agendamentos da sua própria empresa.";

    public record StartAssessmentRequest(boolean consentGiven) {
    }

    public record OpensAssessmentRequest(boolean value) {
    }

    private final VisitService visits;

    public VisitController(VisitService visits) {
        this.visits = visits;
    }

    @GetMapping("/api/v1/companies/{companyId}/appointments/{appointmentId}/visit")
    @PreAuthorize("hasAuthority('contact:read')")
    public VisitView view(@CurrentCompanyId(OWN) UUID companyId, @PathVariable UUID appointmentId) {
        return visits.view(companyId, appointmentId);
    }

    @PostMapping("/api/v1/companies/{companyId}/appointments/{appointmentId}/visit/assessment")
    @PreAuthorize("hasAuthority('trichology:write')")
    public AssessmentDetail startAssessment(@CurrentCompanyId(OWN) UUID companyId, @PathVariable UUID appointmentId,
                                            @RequestBody StartAssessmentRequest request,
                                            @AuthenticationPrincipal CurrentUser user) {
        boolean finance = user.permissions() != null && user.permissions().contains("finance:manage");
        return visits.startAssessment(companyId, appointmentId, request != null && request.consentGiven(),
                user.userId(), finance);
    }

    @PostMapping("/api/v1/companies/{companyId}/appointments/{appointmentId}/visit/session")
    @PreAuthorize("hasAuthority('contact:update')")
    public SessionResult registerSession(@CurrentCompanyId(OWN) UUID companyId, @PathVariable UUID appointmentId,
                                         @AuthenticationPrincipal CurrentUser user) {
        boolean finance = user.permissions() != null && user.permissions().contains("finance:manage");
        return visits.registerSession(companyId, appointmentId, user.userId(), finance);
    }

    @GetMapping("/api/v1/companies/{companyId}/catalog/assessment-items")
    @PreAuthorize("hasAuthority('contact:read')")
    public List<UUID> assessmentItems(@CurrentCompanyId(OWN) UUID companyId) {
        return visits.assessmentItemIds(companyId);
    }

    @PutMapping("/api/v1/companies/{companyId}/catalog/{itemId}/opens-assessment")
    @PreAuthorize("hasAuthority('catalog:manage')")
    public List<UUID> setOpensAssessment(@CurrentCompanyId(OWN) UUID companyId, @PathVariable UUID itemId,
                                         @RequestBody OpensAssessmentRequest request) {
        return visits.setOpensAssessment(companyId, itemId, request.value());
    }
}
