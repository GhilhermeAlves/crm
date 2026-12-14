package com.becommerce.crm.shared.integration;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Algo que aconteceu numa empresa e pode virar aviso para outros sistemas
 * (Conexões › Enviar avisos). {@code type} vem do catálogo, ex.: {@code contact.updated}.
 *
 * @param scope dados usados pelos filtros do aviso (número, funil, etapa, etiqueta, responsável)
 */
public record IntegrationEvent(UUID id, UUID companyId, String type, Instant occurredAt, Map<String, Object> data,
                               Scope scope) {

    /** Campos que os filtros do aviso comparam; nulos quando o evento não tem o dado. */
    public record Scope(UUID channelId, UUID pipelineId, UUID stageId, List<UUID> tagIds, UUID assigneeId) {

        public static final Scope NONE = new Scope(null, null, null, List.of(), null);

        public static Scope channel(UUID channelId, UUID assigneeId) {
            return new Scope(channelId, null, null, List.of(), assigneeId);
        }

        public static Scope deal(UUID pipelineId, UUID stageId, UUID assigneeId) {
            return new Scope(null, pipelineId, stageId, List.of(), assigneeId);
        }

        public static Scope assignee(UUID assigneeId) {
            return new Scope(null, null, null, List.of(), assigneeId);
        }

        public List<UUID> tagIds() {
            return tagIds == null ? List.of() : tagIds;
        }
    }

    public static IntegrationEvent of(UUID companyId, String type, Map<String, Object> data, Scope scope) {
        return new IntegrationEvent(UUID.randomUUID(), companyId, type, Instant.now(),
                data == null ? Map.of() : data, scope == null ? Scope.NONE : scope);
    }
}
