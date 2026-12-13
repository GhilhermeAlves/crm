package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.automation.ai.application.dto.AiGovernanceRequest;
import com.becommerce.crm.automation.ai.application.dto.AiGovernanceResponse;
import com.becommerce.crm.automation.ai.application.service.AiGovernanceService;
import com.becommerce.crm.identity.domain.exception.CrmAccessDeniedException;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Governança do copiloto: liga/desliga a nota no fechamento e mantém as
 * instruções extras aplicadas a todas as sugestões da empresa.
 */
@RestController
public class AiGovernanceController {

    private final AiGovernanceService governanceService;

    public AiGovernanceController(AiGovernanceService governanceService) {
        this.governanceService = governanceService;
    }

    @GetMapping("/api/v1/ai/governance")
    @PreAuthorize("hasAuthority('ai:agent-config')")
    public ResponseEntity<AiGovernanceResponse> get(@AuthenticationPrincipal CurrentUser principal) {
        requireActiveCompany(principal);
        return ResponseEntity.ok(governanceService.get(principal.companyId()));
    }

    @PutMapping("/api/v1/ai/governance")
    @PreAuthorize("hasAuthority('ai:agent-config')")
    public ResponseEntity<AiGovernanceResponse> update(@Valid @RequestBody AiGovernanceRequest request,
                                                       @AuthenticationPrincipal CurrentUser principal) {
        requireActiveCompany(principal);
        return ResponseEntity.ok(governanceService.update(principal.companyId(), request));
    }

    private static void requireActiveCompany(CurrentUser principal) {
        if (principal == null || principal.companyId() == null) {
            throw new CrmAccessDeniedException("Você precisa de uma empresa ativa para configurar a governança.");
        }
    }
}
