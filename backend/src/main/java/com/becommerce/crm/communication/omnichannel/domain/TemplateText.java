package com.becommerce.crm.communication.omnichannel.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Texto de um modelo aprovado, com campos {@code {{1}}} ou {@code {{nome}}}. */
public final class TemplateText {

    private static final Pattern VARIABLE = Pattern.compile("\\{\\{\\s*([a-zA-Z0-9_]+)\\s*}}");

    private TemplateText() {
    }

    /** Campos sem repetir. Os numerados vêm em ordem numérica, que é a ordem em que a Meta os recebe. */
    public static List<String> variables(String body) {
        List<String> names = new ArrayList<>();
        Matcher matcher = VARIABLE.matcher(body);
        while (matcher.find()) {
            if (!names.contains(matcher.group(1))) {
                names.add(matcher.group(1));
            }
        }
        if (names.stream().allMatch(TemplateText::isNumber)) {
            names.sort(Comparator.comparingInt(Integer::parseInt));
        }
        return names;
    }

    public static boolean hasVariables(String text) {
        return text != null && text.contains("{{");
    }

    public static boolean isNumber(String name) {
        return name.matches("\\d{1,4}");
    }

    public static String render(String body, Map<String, String> values) {
        return VARIABLE.matcher(body).replaceAll(m ->
                Matcher.quoteReplacement(values.getOrDefault(m.group(1), m.group())));
    }
}
