package com.becommerce.crm.integration.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Corpo das telas da Fase 3: avisos de saída, chaves de API e MCP. */
public final class PlatformDtos {

    private PlatformDtos() {
    }

    public record OutboundWebhookRequest(@NotBlank @Size(max = 2000) String url,
                                         List<UUID> channelIds,
                                         @Size(max = 255) String description,
                                         Map<String, String> filters,
                                         @NotEmpty List<String> events,
                                         Boolean active) {
    }

    /** {@code secret} só vem ao criar ou gerar um novo. */
    public record OutboundWebhookResponse(UUID id, String url, List<UUID> channelIds, String description,
                                          Map<String, String> filters, List<String> events, boolean active,
                                          LocalDateTime createdAt, String secret) {
    }

    public record ApiKeyRequest(@NotBlank @Size(max = 120) String name, @NotEmpty List<String> packages) {
    }

    /** {@code key} só vem ao criar. */
    public record ApiKeyResponse(UUID id, String name, String keyPrefix, List<String> packages,
                                 LocalDateTime lastUsedAt, LocalDateTime revokedAt, LocalDateTime createdAt,
                                 String key) {
    }

    public record ApiPackage(String key, String label, List<String> permissions) {
    }

    public record McpSettingsRequest(boolean enabled, List<String> enabledTools) {
    }

    /** {@code name} é o identificador técnico; a tela mostra título, área e descrição. */
    public record McpTool(String name, String title, String group, String description, String permission) {
    }

    public record McpSettingsResponse(boolean enabled, List<String> enabledTools, List<McpTool> availableTools) {
    }
}
