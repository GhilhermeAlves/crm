package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.automation.ai.application.dto.AiCredentialDtos.AiCredentialSaveRequest;
import com.becommerce.crm.automation.ai.application.dto.AiCredentialDtos.AiCredentialStatus;
import com.becommerce.crm.automation.ai.application.dto.AiCredentialDtos.AiModelOptions;
import com.becommerce.crm.automation.ai.application.dto.AiCredentialDtos.AiPlatformAccessRequest;
import com.becommerce.crm.automation.ai.application.service.AiCredentialService;
import com.becommerce.crm.identity.domain.exception.CrmAccessDeniedException;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Chave da OpenAI da empresa ativa. A empresa cadastra e remove a própria chave;
 * liberar o uso da chave da plataforma é só do dono do CRM (SUPER_ADMIN).
 *
 * <p>Exceção consciente à regra "CRM_ADMIN sempre passa": CRM_ADMIN é o admin de
 * cada empresa ({@code Membership.COMPANY_ADMIN_ROLE}); se pudesse liberar, um
 * cliente usaria a chave (e o saldo) do dono do CRM.</p>
 */
@RestController
public class AiCredentialController {

    private final AiCredentialService service;

    public AiCredentialController(AiCredentialService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/ai/credentials")
    @PreAuthorize("hasAuthority('ai:agent-config')")
    public ResponseEntity<AiCredentialStatus> get(@AuthenticationPrincipal CurrentUser principal) {
        requireActiveCompany(principal);
        return ResponseEntity.ok(service.status(principal.companyId(), isOwner(principal)));
    }

    @GetMapping("/api/v1/ai/credentials/models")
    @PreAuthorize("hasAuthority('ai:agent-config')")
    public ResponseEntity<AiModelOptions> models(@AuthenticationPrincipal CurrentUser principal) {
        requireActiveCompany(principal);
        return ResponseEntity.ok(service.models(principal.companyId()));
    }

    @PutMapping("/api/v1/ai/credentials")
    @PreAuthorize("hasAuthority('ai:agent-config')")
    public ResponseEntity<AiCredentialStatus> save(@Valid @RequestBody AiCredentialSaveRequest request,
                                                   @AuthenticationPrincipal CurrentUser principal) {
        requireActiveCompany(principal);
        return ResponseEntity.ok(service.save(principal.companyId(), principal.userId(), request.apiKey(),
                isOwner(principal)));
    }

    @DeleteMapping("/api/v1/ai/credentials")
    @PreAuthorize("hasAuthority('ai:agent-config')")
    public ResponseEntity<AiCredentialStatus> remove(@AuthenticationPrincipal CurrentUser principal) {
        requireActiveCompany(principal);
        return ResponseEntity.ok(service.remove(principal.companyId(), principal.userId(), isOwner(principal)));
    }

    @PutMapping("/api/v1/ai/credentials/platform-access")
    @PreAuthorize("hasAuthority('ai:agent-config')")
    public ResponseEntity<AiCredentialStatus> platformAccess(@RequestBody AiPlatformAccessRequest request,
                                                             @AuthenticationPrincipal CurrentUser principal) {
        requireActiveCompany(principal);
        if (!isOwner(principal)) {
            throw new CrmAccessDeniedException("Só o administrador do CRM libera a chave da plataforma.");
        }
        return ResponseEntity.ok(service.setPlatformAccess(principal.companyId(), principal.userId(),
                request.allowed()));
    }

    static boolean isOwner(CurrentUser principal) {
        return principal != null && principal.isPlatformAdmin();
    }

    private static void requireActiveCompany(CurrentUser principal) {
        if (principal == null || principal.companyId() == null) {
            throw new CrmAccessDeniedException("Você precisa de uma empresa ativa para configurar a chave da IA.");
        }
    }
}
