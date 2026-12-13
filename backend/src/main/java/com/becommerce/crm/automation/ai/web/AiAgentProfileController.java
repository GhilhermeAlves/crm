package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.automation.ai.application.dto.AgentDtos.ActiveRequest;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.AgentProfileRequest;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.AgentProfileResponse;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.AgentsOverview;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.ChannelLinkRequest;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.ChannelView;
import com.becommerce.crm.automation.ai.application.dto.AgentDtos.TemplateView;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.AppCategoryView;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.ProposeIntentsRequest;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.ProposeIntentsResponse;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.Readiness;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SandboxRequest;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SandboxResponse;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SenderAgentFile;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.ShadowLogView;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.StatusRequest;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SuiteAddRequest;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SuiteConversationView;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SuiteRunResponse;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.VersionView;
import com.becommerce.crm.automation.ai.application.guardrail.AgentAppCategories;
import com.becommerce.crm.automation.ai.application.service.AgentLabService;
import com.becommerce.crm.automation.ai.application.service.AgentProfileService;
import com.becommerce.crm.automation.ai.application.service.AgentTemplateService;
import com.becommerce.crm.identity.domain.exception.CrmAccessDeniedException;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Agentes de IA por empresa e IAs prontas (Fase 3). Empresa sempre do JWT.
 * Exige {@code ai:agent-config}, a mesma permissão da configuração do agente.
 */
@RestController
@PreAuthorize("hasAuthority('ai:agent-config')")
public class AiAgentProfileController {

    private final AgentProfileService profiles;
    private final AgentTemplateService templates;
    private final AgentLabService lab;

    public AiAgentProfileController(AgentProfileService profiles, AgentTemplateService templates,
                                    AgentLabService lab) {
        this.profiles = profiles;
        this.templates = templates;
        this.lab = lab;
    }

    /** As 10 categorias de app que um agente pode usar, com o que ele nunca faz em cada uma. */
    @GetMapping("/api/v1/ai/app-categories")
    public List<AppCategoryView> appCategories() {
        return AgentAppCategories.all().stream()
                .map(c -> new AppCategoryView(c.code(), c.label(), c.description(), c.neverDo())).toList();
    }

    @GetMapping("/api/v1/ai/templates")
    public List<TemplateView> templates(@AuthenticationPrincipal CurrentUser user) {
        return templates.list(company(user));
    }

    @GetMapping("/api/v1/ai/agent-profiles")
    public AgentsOverview list(@AuthenticationPrincipal CurrentUser user) {
        return profiles.overview(company(user));
    }

    @GetMapping("/api/v1/ai/agent-profiles/{id}")
    public AgentProfileResponse get(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        return profiles.get(company(user), id);
    }

    @PostMapping("/api/v1/ai/agent-profiles")
    public ResponseEntity<AgentProfileResponse> create(@Valid @RequestBody AgentProfileRequest request,
                                                       @AuthenticationPrincipal CurrentUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(profiles.create(company(user), request));
    }

    @PutMapping("/api/v1/ai/agent-profiles/{id}")
    public AgentProfileResponse update(@PathVariable UUID id, @Valid @RequestBody AgentProfileRequest request,
                                       @AuthenticationPrincipal CurrentUser user) {
        return profiles.update(company(user), id, request, user.userId());
    }

    @PostMapping("/api/v1/ai/agent-profiles/{id}/active")
    public AgentProfileResponse setActive(@PathVariable UUID id, @RequestBody ActiveRequest request,
                                          @AuthenticationPrincipal CurrentUser user) {
        return profiles.setActive(company(user), id, request.active());
    }

    @PostMapping("/api/v1/ai/agent-profiles/{id}/default")
    public AgentProfileResponse makeDefault(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        return profiles.makeDefault(company(user), id);
    }

    @DeleteMapping("/api/v1/ai/agent-profiles/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        profiles.delete(company(user), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/v1/ai/agent-profiles/from-template/{code}")
    public ResponseEntity<AgentProfileResponse> fromTemplate(@PathVariable String code,
                                                             @AuthenticationPrincipal CurrentUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(profiles.cloneTemplate(company(user), code));
    }

    @GetMapping("/api/v1/ai/agent-profiles/{id}/export")
    public ResponseEntity<SenderAgentFile> export(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"agente-" + id + ".json\"")
                .body(profiles.export(company(user), id));
    }

    @PostMapping("/api/v1/ai/agent-profiles/import")
    public ResponseEntity<AgentProfileResponse> importJson(@RequestBody SenderAgentFile body,
                                                           @AuthenticationPrincipal CurrentUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(profiles.importJson(company(user), body));
    }

    @PatchMapping("/api/v1/ai/agent-profiles/{id}/status")
    public AgentProfileResponse status(@PathVariable UUID id, @Valid @RequestBody StatusRequest request,
                                       @AuthenticationPrincipal CurrentUser user) {
        return profiles.changeStatus(company(user), id, request.status());
    }

    @GetMapping("/api/v1/ai/agent-profiles/{id}/readiness")
    public Readiness readiness(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        return profiles.readiness(company(user), id);
    }

    @PostMapping("/api/v1/ai/agent-profiles/{id}/duplicate")
    public ResponseEntity<AgentProfileResponse> duplicate(@PathVariable UUID id,
                                                          @AuthenticationPrincipal CurrentUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(profiles.duplicate(company(user), id));
    }

    @GetMapping("/api/v1/ai/agent-profiles/{id}/versions")
    public List<VersionView> versions(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        return profiles.versions(company(user), id);
    }

    @PostMapping("/api/v1/ai/agent-profiles/{id}/versions/{versionId}/restore")
    public AgentProfileResponse restore(@PathVariable UUID id, @PathVariable UUID versionId,
                                        @AuthenticationPrincipal CurrentUser user) {
        return profiles.restore(company(user), id, versionId, user.userId());
    }

    @PostMapping("/api/v1/ai/agent-profiles/{id}/intents/propose")
    public ProposeIntentsResponse proposeIntents(@PathVariable UUID id,
                                                 @Valid @RequestBody ProposeIntentsRequest request,
                                                 @AuthenticationPrincipal CurrentUser user) {
        return lab.proposeIntents(company(user), user.userId(), id, request.description());
    }

    @PostMapping("/api/v1/ai/agent-profiles/{id}/sandbox")
    public SandboxResponse sandbox(@PathVariable UUID id, @Valid @RequestBody SandboxRequest request,
                                   @AuthenticationPrincipal CurrentUser user) {
        return lab.sandbox(company(user), id, request.messages());
    }

    @GetMapping("/api/v1/ai/agent-profiles/{id}/test-suite")
    public List<SuiteConversationView> suite(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        return lab.suite(company(user), id);
    }

    @GetMapping("/api/v1/ai/agent-profiles/test-suite/candidates")
    public List<SuiteConversationView> candidates(@AuthenticationPrincipal CurrentUser user) {
        return lab.candidates(company(user));
    }

    @PostMapping("/api/v1/ai/agent-profiles/{id}/test-suite")
    public List<SuiteConversationView> addToSuite(@PathVariable UUID id, @RequestBody SuiteAddRequest request,
                                                  @AuthenticationPrincipal CurrentUser user) {
        return lab.addToSuite(company(user), id, request.conversationIds());
    }

    @DeleteMapping("/api/v1/ai/agent-profiles/{id}/test-suite/{conversationId}")
    public ResponseEntity<Void> removeFromSuite(@PathVariable UUID id, @PathVariable UUID conversationId,
                                                @AuthenticationPrincipal CurrentUser user) {
        lab.removeFromSuite(company(user), id, conversationId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/v1/ai/agent-profiles/{id}/test-suite/run")
    public SuiteRunResponse runSuite(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        return lab.runSuite(company(user), id);
    }

    @GetMapping("/api/v1/ai/agent-profiles/{id}/shadow-logs")
    public List<ShadowLogView> shadowLogs(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        return lab.shadowLogs(company(user), id);
    }

    @PutMapping("/api/v1/ai/agent-profiles/channels/{channelId}")
    public List<ChannelView> linkChannel(@PathVariable UUID channelId, @RequestBody ChannelLinkRequest request,
                                         @AuthenticationPrincipal CurrentUser user) {
        return profiles.linkChannel(company(user), channelId, request.agentProfileId());
    }

    static UUID company(CurrentUser user) {
        if (user == null || user.companyId() == null) {
            throw new CrmAccessDeniedException("Você precisa de uma empresa ativa para configurar agentes de IA.");
        }
        return user.companyId();
    }
}
