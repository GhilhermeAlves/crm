package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.automation.ai.application.dto.AiInsightResponse;
import com.becommerce.crm.automation.ai.application.dto.AiInsightSnoozeRequest;
import com.becommerce.crm.automation.ai.application.service.AiInsightService;
import com.becommerce.crm.identity.domain.exception.CrmAccessDeniedException;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Insights proativos de operação (fila/SLA) do assistente. A leitura recalcula
 * as métricas e atualiza os insights de forma idempotente; snooze/mute silenciam
 * um insight sem apagar o histórico.
 */
@RestController
public class AiInsightController {

    private final AiInsightService insightService;

    public AiInsightController(AiInsightService insightService) {
        this.insightService = insightService;
    }

    @GetMapping("/api/v1/ai/insights")
    @PreAuthorize("hasAuthority('ai:chat')")
    public ResponseEntity<List<AiInsightResponse>> list(@AuthenticationPrincipal CurrentUser principal) {
        requireActiveCompany(principal);
        return ResponseEntity.ok(insightService.list(principal.companyId()));
    }

    @PostMapping("/api/v1/ai/insights/{id}/snooze")
    @PreAuthorize("hasAuthority('ai:chat')")
    public ResponseEntity<AiInsightResponse> snooze(@PathVariable UUID id,
                                                    @Valid @RequestBody(required = false)
                                                    AiInsightSnoozeRequest request,
                                                    @AuthenticationPrincipal CurrentUser principal) {
        requireActiveCompany(principal);
        int hours = request == null ? 4 : request.hoursOrDefault();
        return ResponseEntity.ok(insightService.snooze(principal.companyId(), id, hours));
    }

    @PostMapping("/api/v1/ai/insights/{id}/mute")
    @PreAuthorize("hasAuthority('ai:chat')")
    public ResponseEntity<AiInsightResponse> mute(@PathVariable UUID id,
                                                  @AuthenticationPrincipal CurrentUser principal) {
        requireActiveCompany(principal);
        return ResponseEntity.ok(insightService.mute(principal.companyId(), id));
    }

    private static void requireActiveCompany(CurrentUser principal) {
        if (principal == null || principal.companyId() == null) {
            throw new CrmAccessDeniedException("Você precisa de uma empresa ativa para ver os insights de IA.");
        }
    }
}
