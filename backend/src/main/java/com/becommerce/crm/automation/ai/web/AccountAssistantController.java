package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.automation.ai.application.assistant.AssistantAccess;
import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.Card;
import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.DecisionRequest;
import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.DismissRequest;
import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.FeedbackRequest;
import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.History;
import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.Report;
import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.Today;
import com.becommerce.crm.automation.ai.application.assistant.AssistantHistoryService;
import com.becommerce.crm.automation.ai.application.assistant.AssistantReportService;
import com.becommerce.crm.automation.ai.application.assistant.AssistantReportService.Period;
import com.becommerce.crm.automation.ai.application.assistant.AssistantTodayService;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository.AskedQuestion;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository.QuestionFilter;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Abas Hoje, Para crescer e Relatório do Assistente da conta. Empresa, usuário e visibilidade vêm
 * sempre do {@link CurrentUser}, nunca do pedido.
 */
@RestController
@RequestMapping("/api/v1/ai/assistant")
public class AccountAssistantController {

    /** Cinco anos de meses: além disso o relatório não tem o que mostrar. */
    private static final int MAX_BACK = 260;

    private final AssistantTodayService today;
    private final AssistantReportService reports;
    private final AssistantHistoryService history;

    public AccountAssistantController(AssistantTodayService today, AssistantReportService reports,
                                      AssistantHistoryService history) {
        this.today = today;
        this.reports = reports;
        this.history = history;
    }

    @GetMapping("/today")
    @PreAuthorize("hasAuthority('ai:chat')")
    public Today today(@AuthenticationPrincipal CurrentUser user) {
        return today.today(access(user));
    }

    @GetMapping("/growth")
    @PreAuthorize("hasAuthority('ai:chat')")
    public List<Card> growth(@AuthenticationPrincipal CurrentUser user) {
        return today.growth(access(user));
    }

    @PostMapping("/dismissals")
    @PreAuthorize("hasAuthority('ai:chat')")
    public ResponseEntity<Void> dismiss(@Valid @RequestBody DismissRequest request,
                                        @AuthenticationPrincipal CurrentUser user) {
        today.dismiss(access(user), request.key(), request.kind());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/report")
    @PreAuthorize("hasAuthority('ai:chat')")
    public Report report(@RequestParam(defaultValue = "WEEK") Period period,
                         @RequestParam(defaultValue = "0") int back,
                         @AuthenticationPrincipal CurrentUser user) {
        return reports.report(access(user), period, Math.clamp(back, 0, MAX_BACK));
    }

    @GetMapping("/questions")
    @PreAuthorize("hasAuthority('ai:chat')")
    public List<AskedQuestion> questions(@RequestParam(defaultValue = "ALL") QuestionFilter filter,
                                         @AuthenticationPrincipal CurrentUser user) {
        return reports.questions(access(user), filter);
    }

    @PostMapping("/messages/{messageId}/feedback")
    @PreAuthorize("hasAuthority('ai:chat')")
    public ResponseEntity<Void> feedback(@PathVariable UUID messageId, @Valid @RequestBody FeedbackRequest request,
                                         @AuthenticationPrincipal CurrentUser user) {
        reports.feedback(access(user), messageId, request.value());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/history")
    @PreAuthorize("hasAuthority('ai:agent-config')")
    public History history(@AuthenticationPrincipal CurrentUser user) {
        return history.overview(access(user));
    }

    @PostMapping("/history/authorize")
    @PreAuthorize("hasAuthority('ai:agent-config')")
    public History authorize(@AuthenticationPrincipal CurrentUser user) {
        return history.authorize(access(user), user.displayName() == null ? user.email() : user.displayName());
    }

    @PostMapping("/history/suggestions/{suggestionId}/decision")
    @PreAuthorize("hasAuthority('ai:agent-config')")
    public ResponseEntity<Void> decide(@PathVariable UUID suggestionId, @Valid @RequestBody DecisionRequest request,
                                       @AuthenticationPrincipal CurrentUser user) {
        history.decide(access(user), suggestionId, request);
        return ResponseEntity.noContent().build();
    }

    private static AssistantAccess access(CurrentUser user) {
        if (user.companyId() == null) {
            throw new CrmAccessDeniedException("Você precisa de uma empresa ativa para usar o assistente.");
        }
        return AssistantAccess.of(user);
    }
}
