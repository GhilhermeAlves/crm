package com.becommerce.crm.integration.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/** Pedidos e respostas da API de Integrações. Segredos nunca voltam nas respostas. */
public final class IntegrationDtos {

    private IntegrationDtos() {
    }

    // ---- Receber dados ----

    /** Mapeamento: caminhos no corpo recebido ({@code $.cliente.telefone}). */
    public record FieldMapping(@Size(max = 200) String phone, @Size(max = 200) String name,
                               Map<String, String> variables) {
        public static FieldMapping empty() {
            return new FieldMapping(null, null, Map.of());
        }
    }

    public record InboundWebhookRequest(@NotBlank @Size(max = 120) String name,
                                        @Pattern(regexp = "ACTIVE|PAUSED") String status,
                                        FieldMapping fieldMapping,
                                        UUID flowId) {
    }

    public record InboundWebhookResponse(UUID id, String name, String status, String tokenPrefix,
                                         Object samplePayload, LocalDateTime sampleReceivedAt,
                                         FieldMapping fieldMapping, UUID flowId, LocalDateTime createdAt,
                                         /** Só na criação ou ao gerar um link novo: depois não aparece mais. */
                                         String token) {
    }

    // ---- Conexões HTTP ----

    /** Autenticação da conexão. {@code type}: NONE, BEARER, BASIC ou API_KEY (cabeçalho). */
    public record AuthConfig(@Pattern(regexp = "NONE|BEARER|BASIC|API_KEY") String type,
                             @Size(max = 2000) String token,
                             @Size(max = 200) String username,
                             @Size(max = 500) String password,
                             @Size(max = 100) String headerName,
                             @Size(max = 2000) String headerValue) {
        @Override
        public String toString() {
            return "AuthConfig[type=" + type + ", ***]";
        }
    }

    public record ConnectionRequest(@NotBlank @Size(max = 120) String name,
                                    @NotNull @Pattern(regexp = "GET|POST|PUT|PATCH|DELETE") String method,
                                    @NotBlank @Size(max = 2000) String url,
                                    Map<String, String> queryParams,
                                    /** Nulo mantém a autenticação atual. */
                                    AuthConfig auth,
                                    /** Nulo mantém os cabeçalhos atuais. */
                                    Map<String, String> headers,
                                    @Size(max = 20000) String bodyTemplate,
                                    boolean showInConversation) {
    }

    public record ConnectionResponse(UUID id, String name, String method, String url,
                                     Map<String, String> queryParams, String authType,
                                     /** Só os nomes: os valores ficam cifrados. */
                                     java.util.List<String> headerNames,
                                     String bodyTemplate, boolean showInConversation,
                                     LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    /** Resultado de um teste ou de "Consultar sistema". */
    public record RunResult(boolean success, Integer httpStatus, long durationMs, Object body, String error) {
    }

    /** Variáveis para testar sem conversa (ex.: {"variavel": {"cpf": "123"}}). */
    public record TestRequest(Map<String, Object> contato, Map<String, Object> mensagem,
                              Map<String, Object> variavel) {
    }

    // ---- Histórico ----

    public record ExecutionLog(UUID id, String direction, UUID sourceId, String sourceName, String target,
                               Integer httpStatus, boolean success, Integer durationMs, String error,
                               Object payload, LocalDateTime createdAt) {
    }
}
