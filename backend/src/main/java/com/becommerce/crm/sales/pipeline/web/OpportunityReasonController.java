package com.becommerce.crm.sales.pipeline.web;

import com.becommerce.crm.sales.pipeline.application.dto.OpportunityReason;
import com.becommerce.crm.sales.pipeline.application.dto.ReasonRequest;
import com.becommerce.crm.sales.pipeline.application.service.OpportunityReasonService;
import com.becommerce.crm.sales.pipeline.domain.ReasonKind;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Motivos oferecidos ao ganhar ({@code WON}) e ao perder ({@code LOST}). */
@RestController
@RequestMapping("/api/v1/companies/{companyId}/opportunity-reasons/{kind}")
public class OpportunityReasonController {

    private static final String DENIED = "Você só pode acessar oportunidades da sua própria empresa.";

    private final OpportunityReasonService service;

    public OpportunityReasonController(OpportunityReasonService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('opportunity:read')")
    public List<OpportunityReason> list(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable ReasonKind kind) {
        return service.list(companyId, kind);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('pipeline:update')")
    public OpportunityReason create(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable ReasonKind kind,
                                    @Valid @RequestBody ReasonRequest request) {
        return service.create(companyId, kind, request.name());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('pipeline:update')")
    public OpportunityReason rename(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable ReasonKind kind,
                                    @PathVariable UUID id, @Valid @RequestBody ReasonRequest request) {
        return service.rename(companyId, kind, id, request.name());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('pipeline:update')")
    public void delete(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable ReasonKind kind,
                       @PathVariable UUID id) {
        service.delete(companyId, kind, id);
    }
}
