package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.automation.ai.application.dto.AiDailyReportResponse;
import com.becommerce.crm.automation.ai.application.service.AiDailyReportService;
import com.becommerce.crm.identity.domain.exception.CrmAccessDeniedException;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Relatório do dia do Léo. Gera um novo relatório a cada chamada e o persiste
 * como conversa do assistente, aparecendo no histórico e no atalho da sidebar.
 */
@RestController
public class AiDailyReportController {

    private final AiDailyReportService reportService;

    public AiDailyReportController(AiDailyReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping("/api/v1/ai/daily-report")
    @PreAuthorize("hasAuthority('ai:chat')")
    public ResponseEntity<AiDailyReportResponse> generate(@AuthenticationPrincipal CurrentUser principal) {
        if (principal == null || principal.companyId() == null) {
            throw new CrmAccessDeniedException("Você precisa de uma empresa ativa para gerar o relatório do dia.");
        }
        return ResponseEntity.ok(reportService.generate(principal.companyId(), principal.userId()));
    }
}
