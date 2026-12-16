package com.becommerce.crm.integration.web;

import com.becommerce.crm.integration.application.ApiKeyService;
import com.becommerce.crm.integration.application.McpService;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * MCP por HTTP (JSON-RPC 2.0, respostas JSON, sem sessão). Autentica com chave
 * {@code dx_live_} (com o pacote "Servidor MCP") ou com o token da conta.
 * Desligado na empresa: 503.
 */
@RestController
@org.springframework.security.access.prepost.PreAuthorize("isAuthenticated()")
public class McpController {

    private final McpService mcp;

    public McpController(McpService mcp) {
        this.mcp = mcp;
    }

    @GetMapping("/mcp")
    public ResponseEntity<Void> stream() {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).header("Allow", "POST").build();
    }

    @PostMapping(value = "/mcp", produces = "application/json")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Object> handle(@AuthenticationPrincipal CurrentUser user,
                                         @RequestBody(required = false) Object body) {
        if (user == null || user.companyId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (user.roles().contains(ApiKeyAuthenticationFilter.ROLE)
                && !user.permissions().contains(ApiKeyService.MCP_PERMISSION)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "Esta chave não tem o pacote \"Servidor MCP\"."));
        }
        if (!mcp.enabled(user.companyId())) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("message", "O servidor MCP está desligado nesta empresa."));
        }
        if (!(body instanceof Map<?, ?> raw)) {
            return ResponseEntity.ok(error(null, -32600, "Envie um objeto JSON-RPC por vez."));
        }
        Map<String, Object> request = (Map<String, Object>) raw;
        Object id = request.get("id");
        String method = String.valueOf(request.get("method"));
        Map<String, Object> params = request.get("params") instanceof Map<?, ?> p
                ? (Map<String, Object>) p : Map.of();
        if (method.startsWith("notifications/")) {
            return ResponseEntity.accepted().build();
        }
        Object result = switch (method) {
            case "initialize" -> Map.of(
                    "protocolVersion", params.getOrDefault("protocolVersion", McpService.PROTOCOL_VERSION),
                    "capabilities", Map.of("tools", Map.of("listChanged", false)),
                    "serverInfo", Map.of("name", "crm", "title", "Clin3D Pro", "version", "1.0.0"));
            case "ping" -> Map.of();
            case "tools/list" -> Map.of("tools", mcp.listTools(user));
            case "tools/call" -> mcp.call(user, String.valueOf(params.get("name")),
                    params.get("arguments") instanceof Map<?, ?> a ? (Map<String, Object>) a : Map.of());
            default -> null;
        };
        if (result == null) {
            return ResponseEntity.ok(error(id, -32601, "Método não suportado: " + method));
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("jsonrpc", "2.0");
        response.put("id", id);
        response.put("result", result);
        return ResponseEntity.ok(response);
    }

    private static Map<String, Object> error(Object id, int code, String message) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("jsonrpc", "2.0");
        response.put("id", id);
        response.put("error", Map.of("code", code, "message", message));
        return response;
    }
}
