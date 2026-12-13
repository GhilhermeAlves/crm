package com.becommerce.crm.integration.application;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Prepara o payload de um parceiro (INBOUND_PARTNER) para o histórico: remove qualquer
 * campo de texto de mensagem e mascara segredos. Só a estrutura e dados de
 * identificação ficam gravados.
 */
public final class PayloadSanitizer {

    /** Campos de conteúdo de mensagem: nunca vão para o histórico. */
    static final Set<String> MESSAGE_FIELDS = Set.of("message", "messages", "mensagem", "mensagens", "text",
            "texto", "body", "corpo", "content", "conteudo", "caption", "legenda", "msg", "conversation",
            "conversa", "transcript", "transcricao", "html");
    /** Campos com cara de segredo: ficam mascarados. */
    static final Set<String> SECRET_FIELDS = Set.of("password", "senha", "token", "secret", "apikey", "api_key",
            "authorization", "access_token", "refresh_token", "card", "cartao", "cvv");

    private static final int MAX_DEPTH = 8;
    private static final int MAX_STRING = 200;

    private PayloadSanitizer() {
    }

    public static Object sanitize(Object payload) {
        return clean(payload, 0);
    }

    private static Object clean(Object value, int depth) {
        if (depth > MAX_DEPTH) {
            return "…";
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            map.forEach((k, v) -> {
                String key = String.valueOf(k);
                String lower = key.toLowerCase().replace("-", "_");
                if (MESSAGE_FIELDS.contains(lower)) {
                    out.put(key, "[removido]");
                } else if (SECRET_FIELDS.contains(lower)) {
                    out.put(key, "***");
                } else {
                    out.put(key, clean(v, depth + 1));
                }
            });
            return out;
        }
        if (value instanceof List<?> list) {
            return list.stream().limit(20).map(v -> clean(v, depth + 1)).toList();
        }
        if (value instanceof String s && s.length() > MAX_STRING) {
            return s.substring(0, MAX_STRING) + "…";
        }
        return value;
    }
}
