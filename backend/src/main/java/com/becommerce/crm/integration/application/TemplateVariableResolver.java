package com.becommerce.crm.integration.application;

import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Troca {@code {{contato.*}}}, {@code {{mensagem.*}}} e {@code {{variavel.*}}} pelos
 * valores do contexto. Caminhos aninhados usam ponto e índice: {@code {{variavel.resposta.itens.0.nome}}}.
 * Variável que não existe vira texto vazio.
 */
public class TemplateVariableResolver {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{\\s*([a-zA-Z]+)\\.([\\w.\\-]+)\\s*}}");

    /** Valores disponíveis para a troca. */
    public record Context(Map<String, Object> contato, Map<String, Object> mensagem, Map<String, Object> variavel) {
        public static Context empty() {
            return new Context(Map.of(), Map.of(), Map.of());
        }
    }

    public String resolve(String template, Context context) {
        return resolve(template, context, UnaryOperator.identity());
    }

    /** Com {@code encoder}: cada valor é codificado (ex.: para URL ou JSON) antes de entrar no texto. */
    public String resolve(String template, Context context, UnaryOperator<String> encoder) {
        if (template == null || !template.contains("{{")) {
            return template;
        }
        Matcher m = PLACEHOLDER.matcher(template);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            Object root = switch (m.group(1).toLowerCase()) {
                case "contato" -> context.contato();
                case "mensagem" -> context.mensagem();
                case "variavel" -> context.variavel();
                default -> null;
            };
            Object value = root == null ? null : JsonPaths.read(root, m.group(2));
            String text = value == null ? "" : value instanceof Map<?, ?> || value instanceof List<?>
                    ? JsonPaths.toJson(value) : String.valueOf(value);
            m.appendReplacement(out, Matcher.quoteReplacement(encoder.apply(text)));
        }
        m.appendTail(out);
        return out.toString();
    }
}
