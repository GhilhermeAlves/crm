package com.becommerce.crm.integration.application;

import com.becommerce.crm.communication.omnichannel.application.port.output.FlowHttpStepRunner;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.integration.application.IntegrationDtos.AuthConfig;
import com.becommerce.crm.integration.application.IntegrationDtos.ConnectionRequest;
import com.becommerce.crm.integration.application.IntegrationDtos.ConnectionResponse;
import com.becommerce.crm.integration.application.IntegrationDtos.RunResult;
import com.becommerce.crm.integration.application.IntegrationDtos.TestRequest;
import com.becommerce.crm.integration.infrastructure.IntegrationRepository;
import com.becommerce.crm.integration.infrastructure.IntegrationRepository.ConnectionRow;
import com.becommerce.crm.integration.infrastructure.SafeHttpExecutor;
import com.becommerce.crm.shared.security.crypto.TenantSecretCipher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Conexões HTTP reutilizáveis: cadastro (credenciais cifradas), teste, "Consultar
 * sistema" na conversa e o passo HTTP_REQUEST dos fluxos.
 */
@Service
public class ExternalConnectionService implements FlowHttpStepRunner {

    static final int MAX_CONNECTIONS = 100;

    private final IntegrationRepository repository;
    private final TenantSecretCipher cipher;
    private final SafeHttpExecutor http;
    private final ExecutionLogService logs;
    private final TemplateVariableResolver templates = new TemplateVariableResolver();

    public ExternalConnectionService(IntegrationRepository repository, TenantSecretCipher cipher,
                                     SafeHttpExecutor http, ExecutionLogService logs) {
        this.repository = repository;
        this.cipher = cipher;
        this.http = http;
        this.logs = logs;
    }

    // ---- Cadastro ----

    @Transactional(readOnly = true)
    public List<ConnectionResponse> list(UUID companyId) {
        return IntegrationTenant.in(companyId, () -> repository.listConnections(companyId).stream()
                .map(this::toResponse).toList());
    }

    @Transactional(readOnly = true)
    public ConnectionResponse get(UUID companyId, UUID id) {
        return IntegrationTenant.in(companyId, () -> toResponse(require(companyId, id)));
    }

    @Transactional
    public ConnectionResponse save(UUID companyId, UUID userId, UUID id, ConnectionRequest request) {
        return IntegrationTenant.in(companyId, () -> {
            ConnectionRow current = id == null ? null : require(companyId, id);
            if (current == null && repository.listConnections(companyId).size() >= MAX_CONNECTIONS) {
                throw new OmnichannelValidationException("Limite de " + MAX_CONNECTIONS + " conexões atingido.");
            }
            validateUrlTemplate(request.url());
            String encryptedAuth = request.auth() == null
                    ? (current == null ? null : current.encryptedAuth())
                    : encryptAuth(request.auth());
            String encryptedHeaders = request.headers() == null
                    ? (current == null ? null : current.encryptedHeaders())
                    : request.headers().isEmpty() ? null : cipher.encrypt(repository.writeJson(cleanMap(request.headers())));
            ConnectionRow row = new ConnectionRow(current == null ? UUID.randomUUID() : current.id(), companyId,
                    request.name().strip(), request.method(), request.url().strip(),
                    repository.writeJson(request.queryParams() == null ? Map.of() : cleanMap(request.queryParams())),
                    encryptedAuth, encryptedHeaders, blankToNull(request.bodyTemplate()),
                    request.showInConversation(), null, null);
            repository.upsertConnection(row, userId);
            return toResponse(require(companyId, row.id()));
        });
    }

    @Transactional
    public void delete(UUID companyId, UUID id) {
        IntegrationTenant.in(companyId, () -> {
            if (!repository.deleteConnection(companyId, id)) {
                throw new OmnichannelNotFoundException(id, "Conexão");
            }
            return null;
        });
    }

    // ---- Execução ----

    /** Teste pela tela, com variáveis de exemplo. */
    public RunResult test(UUID companyId, UUID id, TestRequest request) {
        ConnectionRow row = IntegrationTenant.in(companyId, () -> require(companyId, id));
        TemplateVariableResolver.Context ctx = new TemplateVariableResolver.Context(
                orEmpty(request == null ? null : request.contato()),
                orEmpty(request == null ? null : request.mensagem()),
                orEmpty(request == null ? null : request.variavel()));
        return execute(companyId, row, ctx);
    }

    /** "Consultar sistema" na conversa: só conexões marcadas para aparecer ali. */
    public RunResult runInConversation(UUID companyId, UUID id, UUID conversationId) {
        ConnectionRow row = IntegrationTenant.in(companyId, () -> require(companyId, id));
        if (!row.showInConversation()) {
            throw new OmnichannelValidationException("Esta conexão não está liberada para as conversas.");
        }
        IntegrationRepository.ConversationInfo conv = IntegrationTenant.in(companyId,
                () -> repository.conversation(companyId, conversationId))
                .orElseThrow(() -> new OmnichannelNotFoundException(conversationId, "Conversa"));
        Map<String, Object> contact = contact(companyId, conv.contactId(), conv.phone());
        Map<String, Object> message = new HashMap<>();
        message.put("texto", conv.lastInbound() == null ? "" : conv.lastInbound());
        return execute(companyId, row, new TemplateVariableResolver.Context(contact, message, Map.of()));
    }

    @Override
    public Map<String, Object> run(UUID companyId, UUID connectionId, Context context) {
        ConnectionRow row = IntegrationTenant.in(companyId, () -> repository.findConnection(companyId, connectionId))
                .orElseThrow(() -> new OmnichannelValidationException("A conexão do passo foi apagada."));
        Map<String, Object> message = new HashMap<>();
        message.put("texto", context.lastMessage() == null ? "" : context.lastMessage());
        RunResult result = execute(companyId, row, new TemplateVariableResolver.Context(
                contact(companyId, context.contactId(), context.phone()), message,
                context.variables() == null ? Map.of() : context.variables()));
        if (!result.success()) {
            throw new OmnichannelValidationException("Consulta \"" + row.name() + "\" falhou: "
                    + (result.error() != null ? result.error() : "HTTP " + result.httpStatus()));
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> body = result.body() instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        return body;
    }

    @Override
    public Map<String, Object> contact(UUID companyId, UUID contactId, String phone) {
        Map<String, Object> contact = new HashMap<>();
        if (phone != null) {
            contact.put("telefone", phone);
        }
        if (contactId != null) {
            contact.put("id", contactId.toString());
            contact.putAll(IntegrationTenant.in(companyId, () -> repository.contact(companyId, contactId)));
        }
        return contact;
    }

    RunResult execute(UUID companyId, ConnectionRow row, TemplateVariableResolver.Context ctx) {
        String url;
        Map<String, String> headers = new LinkedHashMap<>();
        String body;
        try {
            url = buildUrl(row, ctx);
            headers.putAll(decryptMap(row.encryptedHeaders()));
            headers.replaceAll((k, v) -> templates.resolve(v, ctx));
            applyAuth(row.encryptedAuth(), headers);
            body = row.bodyTemplate() == null ? null
                    : templates.resolve(row.bodyTemplate(), ctx, looksLikeJson(row.bodyTemplate())
                    ? ExternalConnectionService::jsonEscape : s -> s);
            if (body != null && looksLikeJson(row.bodyTemplate())) {
                headers.putIfAbsent("Content-Type", "application/json");
            }
        } catch (RuntimeException e) {
            logs.record(companyId, ExecutionLogService.OUTBOUND, row.id(), row.name(), row.url(), null, false,
                    null, e.getMessage(), null);
            return new RunResult(false, null, 0, null, e.getMessage());
        }
        String target = row.method() + " " + stripQuery(url);
        try {
            SafeHttpExecutor.Result result = http.execute(row.method(), url, headers, body);
            String error = result.success() ? null : "O sistema respondeu HTTP " + result.status() + ".";
            logs.record(companyId, ExecutionLogService.OUTBOUND, row.id(), row.name(), target, result.status(),
                    result.success(), (int) result.durationMs(), error, Map.of("resposta", result.body()));
            return new RunResult(result.success(), result.status(), result.durationMs(), result.body(), error);
        } catch (RuntimeException e) {
            logs.record(companyId, ExecutionLogService.OUTBOUND, row.id(), row.name(), target, null, false,
                    null, e.getMessage(), null);
            return new RunResult(false, null, 0, null, e.getMessage());
        }
    }

    // ---- util ----

    private String buildUrl(ConnectionRow row, TemplateVariableResolver.Context ctx) {
        String url = templates.resolve(row.url(), ctx, s -> URLEncoder.encode(s, StandardCharsets.UTF_8));
        Map<String, Object> query = repository.readMap(row.queryParams());
        if (!query.isEmpty()) {
            StringBuilder sb = new StringBuilder(url).append(url.contains("?") ? "&" : "?");
            boolean first = true;
            for (Map.Entry<String, Object> e : query.entrySet()) {
                if (!first) {
                    sb.append('&');
                }
                first = false;
                sb.append(URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8)).append('=')
                        .append(URLEncoder.encode(templates.resolve(String.valueOf(e.getValue()), ctx),
                                StandardCharsets.UTF_8));
            }
            url = sb.toString();
        }
        http.validate(url);
        return url;
    }

    private void validateUrlTemplate(String url) {
        String probe = url.strip().replaceAll("\\{\\{[^}]*}}", "x");
        if (!probe.matches("(?i)https?://[^\\s/?#{}]+.*")) {
            throw new OmnichannelValidationException("Use um endereço que comece com http:// ou https://.");
        }
        // O servidor (parte fixa) não pode ter variável nem apontar para rede interna.
        if (url.strip().replaceFirst("(?i)https?://", "").split("[/?#]")[0].contains("{{")) {
            throw new OmnichannelValidationException("O servidor do endereço não pode ter variáveis.");
        }
        try {
            http.validate(probe);
        } catch (SafeHttpExecutor.BlockedTargetException e) {
            throw new OmnichannelValidationException(e.getMessage());
        }
    }

    private String encryptAuth(AuthConfig auth) {
        String type = auth.type() == null ? "NONE" : auth.type();
        if ("NONE".equals(type)) {
            return null;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        switch (type) {
            case "BEARER" -> m.put("token", require(auth.token(), "Informe o token."));
            case "BASIC" -> {
                m.put("username", require(auth.username(), "Informe o usuário."));
                m.put("password", auth.password() == null ? "" : auth.password());
            }
            case "API_KEY" -> {
                m.put("headerName", require(auth.headerName(), "Informe o nome do cabeçalho."));
                m.put("headerValue", require(auth.headerValue(), "Informe a chave."));
            }
            default -> throw new OmnichannelValidationException("Autenticação inválida.");
        }
        return cipher.encrypt(repository.writeJson(m));
    }

    private void applyAuth(String encrypted, Map<String, String> headers) {
        if (encrypted == null) {
            return;
        }
        Map<String, Object> auth = repository.readMap(cipher.decrypt(encrypted));
        switch (String.valueOf(auth.get("type"))) {
            case "BEARER" -> headers.put("Authorization", "Bearer " + auth.get("token"));
            case "BASIC" -> headers.put("Authorization", "Basic " + Base64.getEncoder().encodeToString(
                    (auth.get("username") + ":" + auth.get("password")).getBytes(StandardCharsets.UTF_8)));
            case "API_KEY" -> headers.put(String.valueOf(auth.get("headerName")), String.valueOf(auth.get("headerValue")));
            default -> { }
        }
    }

    private Map<String, String> decryptMap(String encrypted) {
        if (encrypted == null) {
            return Map.of();
        }
        Map<String, String> out = new LinkedHashMap<>();
        repository.readMap(cipher.decrypt(encrypted)).forEach((k, v) -> out.put(k, String.valueOf(v)));
        return out;
    }

    private ConnectionResponse toResponse(ConnectionRow row) {
        String authType = "NONE";
        if (row.encryptedAuth() != null) {
            try {
                authType = String.valueOf(repository.readMap(cipher.decrypt(row.encryptedAuth())).get("type"));
            } catch (RuntimeException e) {
                authType = "ILEGIVEL";
            }
        }
        List<String> headerNames;
        try {
            headerNames = List.copyOf(decryptMap(row.encryptedHeaders()).keySet());
        } catch (RuntimeException e) {
            headerNames = List.of();
        }
        Map<String, String> query = new LinkedHashMap<>();
        repository.readMap(row.queryParams()).forEach((k, v) -> query.put(k, String.valueOf(v)));
        return new ConnectionResponse(row.id(), row.name(), row.method(), row.url(), query, authType, headerNames,
                row.bodyTemplate(), row.showInConversation(), row.createdAt(), row.updatedAt());
    }

    private ConnectionRow require(UUID companyId, UUID id) {
        return repository.findConnection(companyId, id).orElseThrow(() -> new OmnichannelNotFoundException(id, "Conexão"));
    }

    private static String require(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new OmnichannelValidationException(message);
        }
        return value.strip();
    }

    private static Map<String, String> cleanMap(Map<String, String> in) {
        Map<String, String> out = new LinkedHashMap<>();
        in.forEach((k, v) -> {
            if (k != null && !k.isBlank()) {
                if (k.length() > 100 || (v != null && v.length() > 2000)) {
                    throw new OmnichannelValidationException("Parâmetro ou cabeçalho grande demais.");
                }
                out.put(k.strip(), v == null ? "" : v);
            }
        });
        if (out.size() > 30) {
            throw new OmnichannelValidationException("Use até 30 parâmetros ou cabeçalhos.");
        }
        return out;
    }

    private static Map<String, Object> orEmpty(Map<String, Object> m) {
        return m == null ? Map.of() : m;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static boolean looksLikeJson(String s) {
        String t = s.strip();
        return t.startsWith("{") || t.startsWith("[");
    }

    static String jsonEscape(String s) {
        String quoted = com.becommerce.crm.integration.application.JsonPaths.toJson(s);
        return quoted.substring(1, quoted.length() - 1);
    }

    private static String stripQuery(String url) {
        int i = url.indexOf('?');
        return i < 0 ? url : url.substring(0, i);
    }
}
