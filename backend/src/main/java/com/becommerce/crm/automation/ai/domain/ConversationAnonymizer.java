package com.becommerce.crm.automation.ai.domain;

import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Esconde dados pessoais de uma conversa antes de ela ir para o provedor de IA: e-mail, link, telefone,
 * documento e nome. Funciona por regras: nomes conhecidos (cliente e equipe) e os que vêm depois de
 * "meu nome é", "Dr." e afins. Um nome solto no meio da frase pode passar.
 */
public final class ConversationAnonymizer {

    private static final Pattern EMAIL = Pattern.compile("[\\p{L}\\p{N}._%+-]+@[\\p{L}\\p{N}.-]+\\.\\p{L}{2,}");
    private static final Pattern LINK = Pattern.compile("(?i)\\b(?:https?://|www\\.)\\S+");
    private static final Pattern HANDLE = Pattern.compile("(?<![\\p{L}\\p{N}])@[\\p{L}\\p{N}._]{2,}");
    private static final Pattern COMPANY_DOCUMENT =
            Pattern.compile("\\b\\d{2}\\.?\\d{3}\\.?\\d{3}/\\d{4}-?\\d{2}\\b");
    /** Sete ou mais dígitos, com ou sem separador: telefone, CPF, RG, cartão. Datas com barra não entram. */
    private static final Pattern LONG_NUMBER =
            Pattern.compile("(?<![\\d/])\\+?\\(?\\d(?:[\\s().-]{0,2}\\d){6,}(?![\\d/])");
    private static final String CAPITALIZED = "\\p{Lu}[\\p{L}'-]+";
    private static final String FULL_NAME =
            CAPITALIZED + "(?:\\s+(?:d[aeo]s?\\s+|e\\s+)?" + CAPITALIZED + "){0,4}";
    /** A chamada aceita maiúsculas e minúsculas; o nome em si precisa começar com maiúscula. */
    private static final Pattern INTRODUCED = Pattern.compile(
            "(?<![\\p{L}])((?iu:meu nome é|meu nome e|me chamo|nome completo:?|nome:|aqui é [oa]|sou [oa]"
            + "|falo com(?: [oa])?|dra?\\.?|sra?\\.?|dona|seu)\\s+)" + FULL_NAME);

    private static final Set<String> PARTICLES = Set.of("das", "dos", "del", "von", "van");

    private ConversationAnonymizer() {
    }

    public static String anonymize(String text, Collection<String> knownNames) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String safe = EMAIL.matcher(text).replaceAll("[e-mail]");
        safe = LINK.matcher(safe).replaceAll("[link]");
        safe = HANDLE.matcher(safe).replaceAll("[perfil]");
        safe = COMPANY_DOCUMENT.matcher(safe).replaceAll("[documento]");
        safe = LONG_NUMBER.matcher(safe).replaceAll("[número]");
        safe = INTRODUCED.matcher(safe).replaceAll("$1[nome]");
        Pattern known = knownPattern(knownNames);
        return known == null ? safe : known.matcher(safe).replaceAll("[nome]");
    }

    private static Pattern knownPattern(Collection<String> names) {
        List<String> words = names.stream()
                .flatMap(name -> Arrays.stream(name.split("[^\\p{L}]+")))
                .filter(word -> word.length() >= 3 && !PARTICLES.contains(word.toLowerCase(Locale.ROOT)))
                .distinct().sorted(Comparator.comparingInt(String::length).reversed())
                .map(Pattern::quote).toList();
        return words.isEmpty() ? null : Pattern.compile(
                "(?<![\\p{L}\\p{N}])(?:" + String.join("|", words) + ")(?![\\p{L}\\p{N}])",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }
}
