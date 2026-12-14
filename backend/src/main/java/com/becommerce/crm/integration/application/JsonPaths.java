package com.becommerce.crm.integration.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

/** Leitura simples de caminhos em mapas/listas: {@code a.b.0.c} ou {@code $.a.b[0].c}. */
public final class JsonPaths {

    static final ObjectMapper JSON = new ObjectMapper();

    private JsonPaths() {
    }

    public static Object read(Object root, String path) {
        if (root == null || path == null || path.isBlank()) {
            return null;
        }
        String normalized = path.strip();
        if (normalized.startsWith("$")) {
            normalized = normalized.substring(1);
        }
        normalized = normalized.replaceAll("\\[(\\d+)]", ".$1");
        Object current = root;
        for (String part : normalized.split("\\.")) {
            if (part.isEmpty()) {
                continue;
            }
            if (current instanceof Map<?, ?> map) {
                current = map.get(part);
            } else if (current instanceof List<?> list && part.chars().allMatch(Character::isDigit)) {
                int index = Integer.parseInt(part);
                current = index < list.size() ? list.get(index) : null;
            } else {
                return null;
            }
            if (current == null) {
                return null;
            }
        }
        return current;
    }

    public static String toJson(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            return String.valueOf(value);
        }
    }
}
