package com.becommerce.crm.integration.web;

import com.becommerce.crm.integration.application.ExecutionLogService;
import com.becommerce.crm.integration.application.ExternalConnectionService;
import com.becommerce.crm.integration.application.InboundWebhookService;
import com.becommerce.crm.integration.application.IntegrationDtos.ConnectionRequest;
import com.becommerce.crm.integration.application.IntegrationDtos.ConnectionResponse;
import com.becommerce.crm.integration.application.IntegrationDtos.ExecutionLog;
import com.becommerce.crm.integration.application.IntegrationDtos.InboundWebhookRequest;
import com.becommerce.crm.integration.application.IntegrationDtos.InboundWebhookResponse;
import com.becommerce.crm.integration.application.IntegrationDtos.RunResult;
import com.becommerce.crm.integration.application.IntegrationDtos.TestRequest;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Conexões › Integrações: links de receber dados, conexões HTTP e histórico.
 * Cadastro para quem gerencia o atendimento; "Consultar sistema" para quem atende.
 */
@RestController
@RequestMapping("/api/v1/integrations")
public class IntegrationController {

    private final InboundWebhookService inbound;
    private final ExternalConnectionService connections;
    private final ExecutionLogService logs;

    public IntegrationController(InboundWebhookService inbound, ExternalConnectionService connections,
                                 ExecutionLogService logs) {
        this.inbound = inbound;
        this.connections = connections;
        this.logs = logs;
    }

    // ---- Receber dados ----

    @GetMapping("/inbound-webhooks")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public List<InboundWebhookResponse> listInbound(@AuthenticationPrincipal CurrentUser user) {
        return inbound.list(user.companyId());
    }

    @GetMapping("/inbound-webhooks/{id}")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public InboundWebhookResponse getInbound(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        return inbound.get(user.companyId(), id);
    }

    @PostMapping("/inbound-webhooks")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<InboundWebhookResponse> createInbound(@Valid @RequestBody InboundWebhookRequest request,
                                                                @AuthenticationPrincipal CurrentUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(inbound.create(user.companyId(), user.userId(), request));
    }

    @PutMapping("/inbound-webhooks/{id}")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public InboundWebhookResponse updateInbound(@PathVariable UUID id, @Valid @RequestBody InboundWebhookRequest request,
                                                @AuthenticationPrincipal CurrentUser user) {
        return inbound.update(user.companyId(), id, request);
    }

    @PostMapping("/inbound-webhooks/{id}/rotate")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public InboundWebhookResponse rotateInbound(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        return inbound.rotate(user.companyId(), id);
    }

    @DeleteMapping("/inbound-webhooks/{id}")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<Void> deleteInbound(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        inbound.delete(user.companyId(), id);
        return ResponseEntity.noContent().build();
    }

    // ---- Conexões HTTP ----

    @GetMapping("/connections")
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public List<ConnectionResponse> listConnections(@AuthenticationPrincipal CurrentUser user) {
        return connections.list(user.companyId());
    }

    @GetMapping("/connections/{id}")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ConnectionResponse getConnection(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        return connections.get(user.companyId(), id);
    }

    @PostMapping("/connections")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<ConnectionResponse> createConnection(@Valid @RequestBody ConnectionRequest request,
                                                               @AuthenticationPrincipal CurrentUser user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(connections.save(user.companyId(), user.userId(), null, request));
    }

    @PutMapping("/connections/{id}")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ConnectionResponse updateConnection(@PathVariable UUID id, @Valid @RequestBody ConnectionRequest request,
                                               @AuthenticationPrincipal CurrentUser user) {
        return connections.save(user.companyId(), user.userId(), id, request);
    }

    @DeleteMapping("/connections/{id}")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<Void> deleteConnection(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser user) {
        connections.delete(user.companyId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/connections/{id}/test")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public RunResult testConnection(@PathVariable UUID id, @RequestBody(required = false) TestRequest request,
                                    @AuthenticationPrincipal CurrentUser user) {
        return connections.test(user.companyId(), id, request);
    }

    /** "Consultar sistema" dentro da conversa. */
    @PostMapping("/connections/{id}/run")
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public RunResult runInConversation(@PathVariable UUID id, @RequestParam UUID conversationId,
                                       @AuthenticationPrincipal CurrentUser user) {
        return connections.runInConversation(user.companyId(), id, conversationId);
    }

    // ---- Histórico ----

    @GetMapping("/logs")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public List<ExecutionLog> logs(@RequestParam(required = false) String direction,
                                   @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "50") int size,
                                   @AuthenticationPrincipal CurrentUser user) {
        return logs.list(user.companyId(), direction, page, size);
    }
}
