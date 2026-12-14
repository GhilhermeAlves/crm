package com.becommerce.crm.shared.integration;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.ApplicationEventPublisherAware;
import org.springframework.stereotype.Component;

/**
 * Ponto único para os módulos avisarem que algo aconteceu, sem depender de
 * Conexões. Fora do Spring (testes de unidade com {@code new}) não faz nada.
 * Nunca derruba a operação de quem chamou.
 */
@Component
public class IntegrationEvents implements ApplicationEventPublisherAware {

    private static final Logger log = LoggerFactory.getLogger(IntegrationEvents.class);
    private static volatile ApplicationEventPublisher publisher;

    @Override
    public void setApplicationEventPublisher(ApplicationEventPublisher applicationEventPublisher) {
        publisher = applicationEventPublisher;
    }

    public static void emit(UUID companyId, String type, Map<String, Object> data, IntegrationEvent.Scope scope) {
        ApplicationEventPublisher current = publisher;
        if (current == null || companyId == null) {
            return;
        }
        try {
            current.publishEvent(IntegrationEvent.of(companyId, type, data, scope));
        } catch (RuntimeException e) {
            log.warn("[INTEGRACAO][EVENTO] type={} companyId={} não publicado: {}", type, companyId, e.getMessage());
        }
    }

    /** Mapa que aceita valores nulos, na ordem em que foram postos. */
    public static Map<String, Object> data(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            map.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return map;
    }

    private static final com.fasterxml.jackson.databind.ObjectMapper MAPPER =
            new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules();

    /** Nomes dos campos que mudaram entre duas versões do mesmo registro. */
    @SuppressWarnings("unchecked")
    public static java.util.List<String> changedFields(Object before, Object after) {
        if (before == null || after == null) {
            return java.util.List.of();
        }
        try {
            Map<String, Object> a = MAPPER.convertValue(before, Map.class);
            Map<String, Object> b = MAPPER.convertValue(after, Map.class);
            java.util.Set<String> keys = new java.util.TreeSet<>(a.keySet());
            keys.addAll(b.keySet());
            keys.removeAll(java.util.Set.of("updatedAt", "version"));
            return keys.stream().filter(k -> !java.util.Objects.equals(a.get(k), b.get(k))).toList();
        } catch (RuntimeException e) {
            return java.util.List.of();
        }
    }
}
