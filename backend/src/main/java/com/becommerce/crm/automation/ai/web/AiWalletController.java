package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.automation.ai.application.dto.AiWalletResponse;
import com.becommerce.crm.automation.ai.application.dto.AiWalletUpdateRequest;
import com.becommerce.crm.automation.ai.application.service.AiWalletService;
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
 * Carteira única de IA da empresa: saldo, teto mensal, consumo do mês e do dia,
 * além do limite do pipeline. A empresa ativa vem do {@code CurrentUser}.
 */
@RestController
public class AiWalletController {

    private final AiWalletService walletService;

    public AiWalletController(AiWalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping("/api/v1/ai/wallet")
    @PreAuthorize("hasAuthority('ai:agent-config')")
    public ResponseEntity<AiWalletResponse> get(@AuthenticationPrincipal CurrentUser principal) {
        requireActiveCompany(principal);
        return ResponseEntity.ok(walletService.summary(principal.companyId(), principal.userId()));
    }

    @PutMapping("/api/v1/ai/wallet")
    @PreAuthorize("hasAuthority('ai:agent-config')")
    public ResponseEntity<AiWalletResponse> update(@Valid @RequestBody AiWalletUpdateRequest request,
                                                   @AuthenticationPrincipal CurrentUser principal) {
        requireActiveCompany(principal);
        return ResponseEntity.ok(walletService.update(principal.companyId(), principal.userId(), request));
    }

    private static void requireActiveCompany(CurrentUser principal) {
        if (principal == null || principal.companyId() == null) {
            throw new CrmAccessDeniedException("Você precisa de uma empresa ativa para ver a carteira de IA.");
        }
    }
}
