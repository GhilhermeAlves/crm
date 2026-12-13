package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.automation.ai.application.dto.AiConversationRatingRequest;
import com.becommerce.crm.automation.ai.application.dto.AiConversationRatingResponse;
import com.becommerce.crm.automation.ai.application.service.AiConversationRatingService;
import com.becommerce.crm.identity.domain.exception.CrmAccessDeniedException;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Avaliação do copiloto no fechamento de um atendimento (4 critérios, 1 a 5).
 * Respeita a governança da empresa (nota pode estar desativada).
 */
@RestController
public class AiConversationRatingController {

    private final AiConversationRatingService ratingService;

    public AiConversationRatingController(AiConversationRatingService ratingService) {
        this.ratingService = ratingService;
    }

    @PostMapping("/api/v1/ai/conversations/{conversationId}/rating")
    @PreAuthorize("hasAuthority('ai:suggest')")
    public ResponseEntity<AiConversationRatingResponse> rate(
            @PathVariable UUID conversationId,
            @Valid @RequestBody AiConversationRatingRequest request,
            @AuthenticationPrincipal CurrentUser principal) {
        if (principal == null || principal.companyId() == null) {
            throw new CrmAccessDeniedException("Você precisa de uma empresa ativa para avaliar o copiloto.");
        }
        return ResponseEntity.ok(ratingService.rate(principal.companyId(), principal.userId(),
                conversationId, request));
    }
}
