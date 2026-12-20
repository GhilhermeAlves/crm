package com.becommerce.crm.automation.ai.application.agent.knowledge;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Divide um documento da base em trechos que cabem inteiros no prompt, para que a busca ache qualquer parte
 * dele e não só o começo. Junta parágrafos até ~{@value #TARGET_CHARS} caracteres, nunca passa de
 * {@value #MAX_CHARS}, e guarda o título da seção (linha curta isolada ou "# Título") em cada trecho.
 * Parágrafo grande demais é cortado por frases e, em último caso, por palavras.
 */
public final class KnowledgeChunker {

    public static final int TARGET_CHARS = 900;
    public static final int MAX_CHARS = 1200;
    static final int MAX_HEADING_CHARS = 80;
    static final int MAX_INLINE_HEADING_CHARS = 60;
    public static final int MAX_CHUNKS = 400;


    /** {@code heading}: seção do documento onde o trecho está (nulo antes do primeiro título). */
    public record Chunk(int position, String heading, String content) {
    }

    private KnowledgeChunker() {
    }

    public static List<Chunk> split(String content) {
        List<Chunk> chunks = new ArrayList<>();
        if (content == null || content.isBlank()) {
            return chunks;
        }
        String heading = null;
        StringBuilder current = new StringBuilder();
        boolean hasBody = false;
        for (Block section : sections(blocks(content))) {
            String block = section.text();
            String title = section.heading() == null ? headingOf(block)
                    : section.heading() ? block : null;
            if (title != null) {
                // O título também fica no texto: uma linha curta tomada por título nunca se perde.
                if (hasBody) {
                    flush(chunks, heading, current);
                    hasBody = false;
                } else if (current.length() > 0) {
                    current.append("\n");
                }
                heading = title;
                current.append(block);
                continue;
            }
            for (String piece : pieces(block)) {
                if (hasBody && current.length() + 2 + piece.length() > TARGET_CHARS) {
                    flush(chunks, heading, current);
                }
                hasBody = true;
                if (current.length() > 0) {
                    current.append("\n\n");
                }
                current.append(piece);
            }
        }
        flush(chunks, heading, current);
        return chunks.size() > MAX_CHUNKS ? List.copyOf(chunks.subList(0, MAX_CHUNKS)) : chunks;
    }

    /** Parágrafos: grupos de linhas separados por linha em branco, já sem espaços nas pontas. */
    static List<String> blocks(String content) {
        List<String> out = new ArrayList<>();
        StringBuilder block = new StringBuilder();
        for (String line : content.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1)) {
            String l = line.strip();
            if (l.isEmpty()) {
                addBlock(out, block);
            } else {
                if (block.length() > 0) {
                    block.append('\n');
                }
                block.append(l);
            }
        }
        addBlock(out, block);
        return out;
    }

    /**
     * Texto de PDF vem sem linha em branco entre os parágrafos: separa os títulos que aparecem no meio de um
     * bloco ({@link #isInlineHeading}) para cada seção virar um bloco, com o título num bloco só dele.
     */
    static List<Block> sections(List<String> blocks) {
        List<Block> out = new ArrayList<>();
        for (String block : blocks) {
            if (block.indexOf('\n') < 0) {
                out.add(new Block(block, null));
                continue;
            }
            StringBuilder body = new StringBuilder();
            for (String line : block.split("\n")) {
                if (isInlineHeading(line)) {
                    addBody(out, body);
                    out.add(new Block(line.strip(), true));
                } else {
                    if (body.length() > 0) {
                        body.append('\n');
                    }
                    body.append(line);
                }
            }
            addBody(out, body);
        }
        return out;
    }

    /**
     * Bloco de texto; {@code heading}: verdadeiro para título achado no meio do texto, falso para o corpo
     * entre títulos e nulo para um parágrafo inteiro (aí {@link #headingOf} decide).
     */
    record Block(String text, Boolean heading) {
    }

    private static void addBody(List<Block> out, StringBuilder body) {
        if (body.length() > 0) {
            out.add(new Block(body.toString(), false));
            body.setLength(0);
        }
    }

    /**
     * Título dentro de um bloco: linha curta que começa com maiúscula, sem número (linhas de tabela e preço
     * têm) e sem pontuação no fim (o fim de um parágrafo quebrado em linhas tem).
     */
    static boolean isInlineHeading(String line) {
        String l = line.strip();
        if (l.length() < 3 || l.length() > MAX_INLINE_HEADING_CHARS || !Character.isUpperCase(l.charAt(0))) {
            return false;
        }
        if (".!?,;:".indexOf(l.charAt(l.length() - 1)) >= 0) {
            return false;
        }
        return l.chars().noneMatch(Character::isDigit);
    }

    private static void addBlock(List<String> out, StringBuilder block) {
        if (block.length() > 0) {
            out.add(block.toString());
            block.setLength(0);
        }
    }

    /** Título de seção: "# Texto" ou uma única linha curta que não termina como frase. */
    static String headingOf(String block) {
        if (block.indexOf('\n') >= 0) {
            return null;
        }
        String line = block.strip();
        if (line.startsWith("#")) {
            int start = 0;
            while (start < line.length() && line.charAt(start) == '#') {
                start++;
            }
            String title = line.substring(start).strip();
            return title.isEmpty() ? null : cut(title, MAX_HEADING_CHARS);
        }
        if (line.isEmpty() || line.length() > MAX_HEADING_CHARS
                || ".!?,;".indexOf(line.charAt(line.length() - 1)) >= 0) {
            return null;
        }
        // Linha curta só com número ou preço não é título ("R$ 89,90").
        boolean hasLetter = line.codePoints().anyMatch(Character::isLetter);
        return hasLetter && !line.toLowerCase(Locale.ROOT).startsWith("r$") ? line : null;
    }

    /** Frases do parágrafo: corta depois de . ! ? ; : seguidos de espaço, e em cada quebra de linha. */
    static List<String> sentences(String block) {
        List<String> out = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < block.length(); i++) {
            char c = block.charAt(i);
            boolean punctuation = ".!?;:".indexOf(c) >= 0 && i + 1 < block.length()
                    && Character.isWhitespace(block.charAt(i + 1));
            boolean end = c == '\n' || punctuation;
            if (end) {
                out.add(block.substring(start, c == '\n' ? i : i + 1));
                start = i + 1;
            }
        }
        out.add(block.substring(start));
        return out;
    }

    /** Parágrafo em partes de até {@value #MAX_CHARS}: inteiro, por frases ou, por fim, por palavras. */
    static List<String> pieces(String block) {
        if (block.length() <= MAX_CHARS) {
            return List.of(block);
        }
        List<String> out = new ArrayList<>();
        StringBuilder part = new StringBuilder();
        for (String sentence : sentences(block)) {
            String s = sentence.strip();
            if (s.isEmpty()) {
                continue;
            }
            for (String unit : s.length() <= MAX_CHARS ? List.of(s) : byWords(s)) {
                if (part.length() > 0 && part.length() + 1 + unit.length() > MAX_CHARS) {
                    out.add(part.toString());
                    part.setLength(0);
                }
                if (part.length() > 0) {
                    part.append(' ');
                }
                part.append(unit);
            }
        }
        if (part.length() > 0) {
            out.add(part.toString());
        }
        return out;
    }

    private static List<String> byWords(String text) {
        List<String> out = new ArrayList<>();
        StringBuilder part = new StringBuilder();
        for (String word : text.split(" ")) {
            if (word.isEmpty()) {
                continue;
            }
            String w = word.length() > MAX_CHARS ? word.substring(0, MAX_CHARS) : word;
            if (part.length() > 0 && part.length() + 1 + w.length() > MAX_CHARS) {
                out.add(part.toString());
                part.setLength(0);
            }
            if (part.length() > 0) {
                part.append(' ');
            }
            part.append(w);
        }
        if (part.length() > 0) {
            out.add(part.toString());
        }
        return out;
    }

    private static void flush(List<Chunk> chunks, String heading, StringBuilder current) {
        if (current.length() > 0) {
            chunks.add(new Chunk(chunks.size(), heading, current.toString()));
            current.setLength(0);
        }
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
