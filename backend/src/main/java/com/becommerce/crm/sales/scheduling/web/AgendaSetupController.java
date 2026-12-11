package com.becommerce.crm.sales.scheduling.web;

import com.becommerce.crm.sales.scheduling.application.dto.AgendaSetupRequest;
import com.becommerce.crm.sales.scheduling.application.dto.AgendaStatusResponse;
import com.becommerce.crm.sales.scheduling.application.service.AgendaSetupService;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class AgendaSetupController {

    private final AgendaSetupService service;

    public AgendaSetupController(AgendaSetupService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/companies/{companyId}/agenda/status")
    @PreAuthorize("hasAuthority('appointment:read')")
    public ResponseEntity<AgendaStatusResponse> status(
            @CurrentCompanyId("Você só pode acessar a agenda da sua própria empresa.") UUID companyId) {
        return ResponseEntity.ok(service.status(companyId));
    }

    @PostMapping("/api/v1/companies/{companyId}/agenda/setup")
    @PreAuthorize("hasAuthority('scheduling:configure')")
    public ResponseEntity<AgendaStatusResponse> setup(
            @CurrentCompanyId("Você só pode configurar a agenda da sua própria empresa.") UUID companyId,
            @Valid @RequestBody AgendaSetupRequest request) {
        return ResponseEntity.ok(service.setup(companyId, request));
    }
}
