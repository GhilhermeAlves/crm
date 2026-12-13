package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.automation.ai.application.dto.AiSuggestionResponse;
import com.becommerce.crm.automation.ai.application.port.input.AiSuggestionUseCase;
import com.becommerce.crm.identity.domain.exception.CrmAccessDeniedException;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Sugestão de resposta com IA (Sprint 20, Módulo de IA). Gera uma resposta
 * sugerida para uma conversa omnichannel com base no histórico de mensagens.
 */
@RestController
public class AiSuggestionController {

    private final AiSuggestionUseCase aiSuggestionUseCase;
    private final com.becommerce.crm.automation.ai.application.service.ConversationSummaryService summaryService;
    private final com.becommerce.crm.automation.ai.application.service.AiGovernanceService governanceService;

    public AiSuggestionController(AiSuggestionUseCase aiSuggestionUseCase,
                                  com.becommerce.crm.automation.ai.application.service.ConversationSummaryService
                                          summaryService,
                                  com.becommerce.crm.automation.ai.application.service.AiGovernanceService
                                          governanceService) {
        this.aiSuggestionUseCase = aiSuggestionUseCase;
        this.summaryService = summaryService;
        this.governanceService = governanceService;
    }

    /** Resumo da conversa do atendimento, para quem vai continuar o atendimento. */
    @org.springframework.web.bind.annotation.PostMapping("/api/v1/ai/inbox/{conversationId}/summary")
    @PreAuthorize("hasAuthority('ai:suggest') and hasAuthority('omnichannel:read')")
    public ResponseEntity<com.becommerce.crm.automation.ai.application.dto.ConversationSummaryResponse> summarize(
            @PathVariable UUID conversationId,
            @AuthenticationPrincipal CurrentUser principal) {
        if (principal.companyId() == null) {
            throw new CrmAccessDeniedException("Você precisa de uma empresa ativa para usar a IA.");
        }
        return ResponseEntity.ok(summaryService.summarize(principal.companyId(), principal.userId(), conversationId));
    }

    @GetMapping("/api/v1/ai/suggestions/{conversationId}")
    @PreAuthorize("hasAuthority('ai:suggest')")
    public ResponseEntity<AiSuggestionResponse> suggest(
            @PathVariable UUID conversationId,
            @AuthenticationPrincipal CurrentUser principal) {
        if (principal.companyId() == null) {
            throw new CrmAccessDeniedException("Você precisa de uma empresa ativa para usar a IA.");
        }
        AiSuggestionResponse response = aiSuggestionUseCase.suggest(principal.companyId(), conversationId,
                governanceService.copilotExtraInstructions(principal.companyId()));
        return ResponseEntity.ok(response);
    }
}