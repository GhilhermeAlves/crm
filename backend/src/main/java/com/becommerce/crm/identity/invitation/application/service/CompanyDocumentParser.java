package com.becommerce.crm.identity.invitation.application.service;

import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.CompanyPrefill;
import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.DocumentReadResponse;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reconhece, pelo texto de um PDF, o cartão CNPJ da Receita, a CNH e o
 * comprovante de CPF, e devolve os campos da empresa que eles trazem. Sem IA
 * e sem IO: recebe o texto já extraído. Os títulos são comparados sem acento,
 * em maiúsculas; o valor de um campo é a linha logo abaixo do título (ou o que
 * vem depois de "Título:" na mesma linha).
 */
final class CompanyDocumentParser {

    static final String CNPJ_CARD = "CNPJ_CARD";
    static final String CNH = "CNH";
    static final String CPF_RECEIPT = "CPF_RECEIPT";

    private static final Pattern CNPJ = Pattern.compile("\\d{2}\\.\\d{3}\\.\\d{3}/\\d{4}-\\d{2}");
    private static final Pattern CPF = Pattern.compile("\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}");
    private static final Pattern CEP = Pattern.compile("\\d{2}\\.?\\d{3}-?\\d{3}");
    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
    private static final Pattern UF = Pattern.compile("[A-Z]{2}");
    /** Campo vazio no cartão CNPJ: a Receita imprime asteriscos. */
    private static final Pattern PLACEHOLDER = Pattern.compile("[*\\-.\\s]*");

    /** Todos os títulos do cartão CNPJ: um título nunca é o valor do anterior. */
    private static final Set<String> CNPJ_LABELS = Set.of(
            "NUMERO DE INSCRICAO", "DATA DE ABERTURA", "NOME EMPRESARIAL",
            "TITULO DO ESTABELECIMENTO (NOME DE FANTASIA)", "PORTE",
            "CODIGO E DESCRICAO DA ATIVIDADE ECONOMICA PRINCIPAL",
            "CODIGO E DESCRICAO DAS ATIVIDADES ECONOMICAS SECUNDARIAS",
            "CODIGO E DESCRICAO DA NATUREZA JURIDICA", "LOGRADOURO", "NUMERO", "COMPLEMENTO", "CEP",
            "BAIRRO/DISTRITO", "MUNICIPIO", "UF", "ENDERECO ELETRONICO", "TELEFONE",
            "ENTE FEDERATIVO RESPONSAVEL (EFR)", "SITUACAO CADASTRAL", "DATA DA SITUACAO CADASTRAL",
            "MOTIVO DE SITUACAO CADASTRAL", "SITUACAO ESPECIAL", "DATA DA SITUACAO ESPECIAL");

    private static final Set<String> CNH_LABELS = Set.of(
            "NOME E SOBRENOME", "NOME", "1A HABILITACAO", "DATA, LOCAL E UF DE NASCIMENTO", "NACIONALIDADE",
            "DATA DE EMISSAO", "VALIDADE", "CAT. HAB.", "DOC. IDENTIDADE / ORGAO EMISSOR / UF", "CPF",
            "NO REGISTRO", "FILIACAO", "OBSERVACOES", "LOCAL");

    private CompanyDocumentParser() {
    }

    /** Documento reconhecido com ao menos um campo achado, ou {@code null}. */
    static DocumentReadResponse parse(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        Lines lines = new Lines(text);
        String all = normalize(text);
        CompanyPrefill company;
        String type;
        if (all.contains("CADASTRO NACIONAL DA PESSOA JURIDICA") || all.contains("NOME EMPRESARIAL")) {
            type = CNPJ_CARD;
            company = cnpjCard(lines, text);
        } else if (all.contains("CARTEIRA NACIONAL DE HABILITACAO")) {
            type = CNH;
            company = person(lines, text, lines.after(CNH_LABELS, "NOME E SOBRENOME", "NOME"),
                    lines.after(CNH_LABELS, "CPF"));
        } else if (all.contains("CADASTRO DE PESSOAS FISICAS") || all.contains("SITUACAO CADASTRAL NO CPF")) {
            type = CPF_RECEIPT;
            company = person(lines, text, lines.after(Set.of(), "NOME"),
                    lines.after(Set.of(), "NO DO CPF", "N DO CPF", "CPF"));
        } else {
            return null;
        }
        return company == null ? null : new DocumentReadResponse(type, company);
    }

    private static CompanyPrefill cnpjCard(Lines lines, String text) {
        String legalName = lines.after(CNPJ_LABELS, "NOME EMPRESARIAL");
        String tradingName = lines.after(CNPJ_LABELS, "TITULO DO ESTABELECIMENTO (NOME DE FANTASIA)");
        String cnpj = first(CNPJ, lines.after(CNPJ_LABELS, "NUMERO DE INSCRICAO"));
        String phone = lines.after(CNPJ_LABELS, "TELEFONE");
        if (phone != null) {
            phone = phone.split("/")[0].trim();
        }
        String state = lines.after(CNPJ_LABELS, "UF");
        CompanyPrefill prefill = new CompanyPrefill(
                cut(legalName, 255),
                cut(tradingName != null ? tradingName : legalName, 255),
                cnpj != null ? cnpj : first(CNPJ, text),
                lower(first(EMAIL, lines.after(CNPJ_LABELS, "ENDERECO ELETRONICO"))),
                cut(phone, 30),
                cep(lines.after(CNPJ_LABELS, "CEP")),
                cut(lines.after(CNPJ_LABELS, "LOGRADOURO"), 255),
                cut(lines.after(CNPJ_LABELS, "NUMERO"), 20),
                cut(lines.after(CNPJ_LABELS, "COMPLEMENTO"), 255),
                cut(lines.after(CNPJ_LABELS, "BAIRRO/DISTRITO"), 120),
                cut(lines.after(CNPJ_LABELS, "MUNICIPIO"), 120),
                state != null && UF.matcher(state.toUpperCase(Locale.ROOT)).matches()
                        ? state.toUpperCase(Locale.ROOT) : null);
        return prefill.toMap().isEmpty() ? null : prefill;
    }

    /** CNH e comprovante de CPF: nome e CPF; endereço fica para o CEP. */
    private static CompanyPrefill person(Lines lines, String text, String name, String cpfLine) {
        String cpf = first(CPF, cpfLine);
        if (cpf == null) {
            cpf = first(CPF, text);
        }
        String cleanName = name != null && !CPF.matcher(name).find() ? cut(name, 255) : null;
        if (cleanName == null && cpf == null) {
            return null;
        }
        return new CompanyPrefill(cleanName, cleanName, cpf, null, null, null, null, null, null, null, null,
                null);
    }

    static String normalize(String value) {
        String noAccents = Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return noAccents.replace('º', 'O').replace('ª', 'A')
                .toUpperCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    private static String first(Pattern pattern, String value) {
        if (value == null) {
            return null;
        }
        Matcher m = pattern.matcher(value);
        return m.find() ? m.group() : null;
    }

    private static String cep(String value) {
        String found = first(CEP, value);
        if (found == null) {
            return null;
        }
        String digits = found.replaceAll("\\D", "");
        return digits.substring(0, 5) + "-" + digits.substring(5);
    }

    private static String lower(String value) {
        return value == null ? null : value.toLowerCase(Locale.ROOT);
    }

    private static String cut(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max).trim();
    }

    /** Linhas do texto, com a forma normalizada ao lado para achar os títulos. */
    private static final class Lines {
        private final List<String> raw = new ArrayList<>();
        private final List<String> keys = new ArrayList<>();

        Lines(String text) {
            for (String line : text.split("\\R")) {
                String trimmed = line.strip();
                if (!trimmed.isEmpty()) {
                    raw.add(trimmed);
                    keys.add(normalize(trimmed));
                }
            }
        }

        /**
         * Valor do primeiro título achado: a linha seguinte, se não for outro
         * título nem asteriscos; ou o que vem depois de "Título:" na mesma linha.
         */
        String after(Set<String> labels, String... wanted) {
            for (String label : wanted) {
                for (int i = 0; i < keys.size(); i++) {
                    String key = keys.get(i);
                    if (key.startsWith(label + ":")) {
                        String inline = raw.get(i).substring(raw.get(i).indexOf(':') + 1).strip();
                        String value = clean(inline);
                        if (value != null) {
                            return value;
                        }
                    }
                    if (key.equals(label) && i + 1 < keys.size() && !labels.contains(keys.get(i + 1))) {
                        String value = clean(raw.get(i + 1));
                        if (value != null) {
                            return value;
                        }
                    }
                }
            }
            return null;
        }

        private static String clean(String value) {
            if (value == null || PLACEHOLDER.matcher(value).matches()) {
                return null;
            }
            return value;
        }
    }
}
