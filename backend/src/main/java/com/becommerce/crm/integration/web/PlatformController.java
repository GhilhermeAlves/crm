package com.becommerce.crm.integration.web;

import com.becommerce.crm.integration.application.ApiKeyService;
import com.becommerce.crm.integration.application.McpService;
import com.becommerce.crm.integration.application.OutboundEventCatalog;
import com.becommerce.crm.integration.application.OutboundWebhookService;
import com.becommerce.crm.integration.application.PlatformDtos.ApiKeyRequest;
import com.becommerce.crm.integration.application.PlatformDtos.ApiKeyResponse;
import com.becommerce.crm.integration.application.PlatformDtos.ApiPackage;
import com.becommerce.crm.integration.application.PlatformDtos.McpSettingsRequest;
import com.becommerce.crm.integration.application.PlatformDtos.McpSettingsResponse;
import com.becommerce.crm.integration.application.PlatformDtos.OutboundWebhookRequest;
import com.becommerce.crm.integration.application.PlatformDtos.OutboundWebhookResponse;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Conexões › Integrações: Enviar avisos, Chaves de API e Servidor MCP. Só quem administra a empresa. */
@RestController
@RequestMapping("/api/v1/integrations")
@PreAuthorize("hasAuthority('company:update') and !hasRole('API_KEY')")
public class PlatformController {

    private final OutboundWebhookService webhooks;
    private final ApiKeyService keys;
    private final McpService mcp;

    public PlatformController(OutboundWebhookService webhooks, ApiKeyService keys, McpService mcp) {
        this.webhooks = webhooks;
        this.keys = keys;
        this.mcp = mcp;
    }

    @GetMapping("/outbound-webhooks/catalog")
    public List<OutboundEventCatalog.Group> catalog() {
        return OutboundEventCatalog.GROUPS;
    }

    @GetMapping("/outbound-webhooks")
    public List<OutboundWebhookResponse> listWebhooks(@AuthenticationPrincipal CurrentUser user) {
        return webhooks.list(user.companyId());
    }

    @PostMapping("/outbound-webhooks")
    @ResponseStatus(HttpStatus.CREATED)
    public OutboundWebhookResponse createWebhook(@AuthenticationPrincipal CurrentUser user,
                                                 @Valid @RequestBody OutboundWebhookRequest request) {
        return webhooks.create(user.companyId(), request, user.userId());
    }

    @PutMapping("/outbound-webhooks/{id}")
    public OutboundWebhookResponse updateWebhook(@AuthenticationPrincipal CurrentUser user, @PathVariable UUID id,
                                                 @Valid @RequestBody OutboundWebhookRequest request) {
        return webhooks.update(user.companyId(), id, request);
    }

    @PostMapping("/outbound-webhooks/{id}/rotate-secret")
    public OutboundWebhookResponse rotateSecret(@AuthenticationPrincipal CurrentUser user, @PathVariable UUID id) {
        return webhooks.rotateSecret(user.companyId(), id);
    }

    @DeleteMapping("/outbound-webhooks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteWebhook(@AuthenticationPrincipal CurrentUser user, @PathVariable UUID id) {
        webhooks.delete(user.companyId(), id);
    }

    @GetMapping("/api-keys/packages")
    public List<ApiPackage> packages() {
        return ApiKeyService.PACKAGES;
    }

    @GetMapping("/api-keys")
    public List<ApiKeyResponse> listKeys(@AuthenticationPrincipal CurrentUser user) {
        return keys.list(user.companyId());
    }

    @PostMapping("/api-keys")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiKeyResponse createKey(@AuthenticationPrincipal CurrentUser user,
                                    @Valid @RequestBody ApiKeyRequest request) {
        return keys.create(user, request);
    }

    @DeleteMapping("/api-keys/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeKey(@AuthenticationPrincipal CurrentUser user, @PathVariable UUID id) {
        keys.revoke(user.companyId(), id);
    }

    @GetMapping("/mcp-settings")
    public McpSettingsResponse mcpSettings(@AuthenticationPrincipal CurrentUser user) {
        return mcp.settings(user.companyId());
    }

    @PutMapping("/mcp-settings")
    public McpSettingsResponse saveMcp(@AuthenticationPrincipal CurrentUser user,
                                       @RequestBody McpSettingsRequest request) {
        return mcp.save(user.companyId(), request);
    }
}
