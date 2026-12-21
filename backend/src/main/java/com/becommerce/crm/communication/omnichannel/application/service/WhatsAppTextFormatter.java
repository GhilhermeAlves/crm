package com.becommerce.crm.communication.omnichannel.application.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converte o markdown que o modelo às vezes escreve para a formatação do WhatsApp: {@code **negrito**} vira
 * {@code *negrito*}, {@code __itálico__} vira {@code _itálico_}, {@code ~~riscado~~} vira {@code ~riscado~},
 * título ({@code ## Título}) vira linha em negrito e link {@code [texto](url)} vira "texto: url".
 * Sem isso o cliente vê os asteriscos duplos e os colchetes.
 */
final class WhatsAppTextFormatter {

    private static final Pattern BOLD = Pattern.compile("\\*\\*([^*\\n]+)\\*\\*");
    private static final Pattern ITALIC = Pattern.compile("__([^_\\n]+)__");
    private static final Pattern STRIKE = Pattern.compile("~~([^~\\n]+)~~");
    private static final Pattern HEADING = Pattern.compile("(?m)^#{1,6}[ \\t]+([^\\n]+)$");
    private static final Pattern LINK = Pattern.compile("\\[([^\\]\\n]+)]\\((https?://[^)\\s]+)\\)");
    private static final Pattern URL = Pattern.compile("https?://\\S+");

    private WhatsAppTextFormatter() {
    }

    static String toWhatsApp(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String out = LINK.matcher(text).replaceAll(m -> Matcher.quoteReplacement(link(m.group(1), m.group(2))));
        // Endereços ficam intactos: um "__" num token de link não pode virar itálico.
        StringBuilder sb = new StringBuilder();
        Matcher url = URL.matcher(out);
        int last = 0;
        while (url.find()) {
            sb.append(formatPlain(out.substring(last, url.start()))).append(url.group());
            last = url.end();
        }
        return sb.append(formatPlain(out.substring(last))).toString();
    }

    private static String formatPlain(String text) {
        String out = BOLD.matcher(text).replaceAll("*$1*");
        out = ITALIC.matcher(out).replaceAll("_$1_");
        out = STRIKE.matcher(out).replaceAll("~$1~");
        return HEADING.matcher(out).replaceAll(m -> "*" + Matcher.quoteReplacement(stripStars(m.group(1))) + "*");
    }

    /** Título que já vinha em negrito ("## **Total**") não ganha asterisco duplo. */
    private static String stripStars(String title) {
        String t = title.strip();
        while (t.length() > 1 && t.startsWith("*") && t.endsWith("*")) {
            t = t.substring(1, t.length() - 1).strip();
        }
        return t;
    }

    private static String link(String label, String url) {
        return label.strip().equals(url) ? url : label.strip() + ": " + url;
    }
}
