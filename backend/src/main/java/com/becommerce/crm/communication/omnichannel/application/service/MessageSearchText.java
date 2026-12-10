package com.becommerce.crm.communication.omnichannel.application.service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Separa a busca em palavras soltas e frases entre aspas. */
public record MessageSearchText(String words, List<String> phrases) {

    private static final Pattern QUOTED = Pattern.compile("[\"“”]([^\"“”]+)[\"“”]");
    private static final int MIN_LENGTH = 2;

    public static MessageSearchText parse(String text) {
        String input = text == null ? "" : text;
        List<String> phrases = new ArrayList<>();
        Matcher matcher = QUOTED.matcher(input);
        while (matcher.find()) {
            String phrase = matcher.group(1).trim().replaceAll("\\s+", " ");
            if (!phrase.isEmpty()) {
                phrases.add(phrase);
            }
        }
        String words = matcher.replaceAll(" ").replaceAll("[\"“”]", " ").trim().replaceAll("\\s+", " ");
        return new MessageSearchText(words, List.copyOf(phrases));
    }

    public boolean isTooShort() {
        return words.length() + phrases.stream().mapToInt(String::length).sum() < MIN_LENGTH;
    }
}
