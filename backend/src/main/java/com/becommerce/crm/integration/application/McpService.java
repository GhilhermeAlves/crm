package com.becommerce.crm.integration.application;

import com.becommerce.crm.automation.ai.application.context.AiPermissionContext;
import com.becommerce.crm.automation.ai.application.tool.AiTool;
import com.becommerce.crm.automation.ai.application.tool.AiToolContext;
import com.becommerce.crm.automation.ai.application.tool.AiToolRegistry;
import com.becommerce.crm.automation.ai.application.tool.AiToolResult;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.integration.application.PlatformDtos.McpSettingsRequest;
import com.becommerce.crm.integration.application.PlatformDtos.McpSettingsResponse;
import com.becommerce.crm.integration.application.PlatformDtos.McpTool;
import com.becommerce.crm.integration.infrastructure.PlatformRepository;
import com.becommerce.crm.integration.infrastructure.PlatformRepository.McpSettings;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Servidor MCP da empresa: expõe as ferramentas de leitura da IA que a empresa ligou.
 * Cada chamada roda com a empresa e as permissões de quem chamou (o RLS vale igual).
 */
@Service
public class McpService {

    public static final String PROTOCOL_VERSION = "2025-06-18";

    private final PlatformRepository repository;
    private final AiToolRegistry registry;
    private final ObjectMapper json;

    public McpService(PlatformRepository repository, AiToolRegistry registry, ObjectMapper json) {
        this.repository = repository;
        this.registry = registry;
        this.json = json;
    }

    /** Só leitura: ferramentas que escrevem pedem confirmação na conversa e ficam de fora. */
    List<AiTool> exposable() {
        return registry.list().stream().filter(t -> "READ".equalsIgnoreCase(t.risk())).toList();
    }

    @Transactional(readOnly = true)
    public McpSettingsResponse settings(java.util.UUID companyId) {
        McpSettings s = IntegrationTenant.in(companyId, () -> repository.mcp(companyId));
        return new McpSettingsResponse(s.enabled(), s.enabledTools(), exposable().stream()
                .sorted(Comparator.comparingInt(t -> McpToolLabels.order(t.name())))
                .map(McpService::toDto).toList());
    }

    private static McpTool toDto(AiTool tool) {
        McpToolLabels.Label label = McpToolLabels.of(tool.name(), tool.description());
        return new McpTool(tool.name(), label.title(), label.group(), label.summary(), tool.requiredPermission());
    }

    @Transactional
    public McpSettingsResponse save(java.util.UUID companyId, McpSettingsRequest request) {
        Set<String> known = exposable().stream().map(AiTool::name).collect(java.util.stream.Collectors.toSet());
        List<String> tools = request.enabledTools() == null ? List.of()
                : request.enabledTools().stream().distinct().toList();
        for (String t : tools) {
            if (!known.contains(t)) {
                throw new OmnichannelValidationException("Ferramenta desconhecida: " + t);
            }
        }
        IntegrationTenant.in(companyId, () -> {
            repository.saveMcp(companyId, request.enabled(), tools);
            return null;
        });
        return settings(companyId);
    }

    @Transactional(readOnly = true)
    public boolean enabled(java.util.UUID companyId) {
        return IntegrationTenant.in(companyId, () -> repository.mcp(companyId).enabled());
    }

    /** Ligadas pela empresa e permitidas para quem chama. */
    @Transactional(readOnly = true)
    public List<AiTool> tools(CurrentUser user) {
        Set<String> on = Set.copyOf(IntegrationTenant.in(user.companyId(),
                () -> repository.mcp(user.companyId()).enabledTools()));
        AiPermissionContext perms = new AiPermissionContext(user.permissions());
        return exposable().stream().filter(t -> on.contains(t.name()))
                .filter(t -> perms.has(t.requiredPermission())).toList();
    }

    public List<Map<String, Object>> listTools(CurrentUser user) {
        return tools(user).stream().map(t -> {
            Map<String, Object> m = new LinkedHashMap<>();
            String title = McpToolLabels.of(t.name(), t.description()).title();
            m.put("name", t.name());
            m.put("title", title);
            m.put("description", t.description());
            m.put("inputSchema", t.inputSchema() == null ? Map.of("type", "object") : t.inputSchema());
            // Clientes mais antigos só leem o título daqui.
            m.put("annotations", Map.of("title", title, "readOnlyHint", true));
            return m;
        }).toList();
    }

    public Map<String, Object> call(CurrentUser user, String name, Map<String, Object> arguments) {
        boolean allowed = tools(user).stream().anyMatch(t -> t.name().equals(name));
        AiToolResult result = allowed
                ? IntegrationTenant.in(user.companyId(), () -> registry.execute(name, new AiToolContext(
                        user.companyId(), user.userId(), new AiPermissionContext(user.permissions())),
                        arguments == null ? Map.of() : arguments))
                : AiToolResult.fail(name, "Ferramenta não disponível: " + name);
        String text;
        try {
            text = result.success() ? json.writeValueAsString(result.data()) : result.error();
        } catch (Exception e) {
            text = String.valueOf(result.data());
        }
        return Map.of("content", List.of(Map.of("type", "text", "text", text == null ? "" : text)),
                "isError", !result.success());
    }
}
