package com.becommerce.crm.clinical.trichology.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiMediaProvider;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider.ChatMessage;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider.ChatRequest;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider.GenerationParams;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.becommerce.crm.clinical.trichology.application.dto.TrichologyDtos.AssessmentDetail;
import com.becommerce.crm.clinical.trichology.application.port.out.TrichologyRepositories.CatalogRepository;
import com.becommerce.crm.clinical.trichology.domain.AssessmentData.LabResult;
import com.becommerce.crm.clinical.trichology.domain.CatalogItems.Marker;
import com.becommerce.crm.clinical.trichology.domain.exception.TrichologyValidationException;
import com.becommerce.crm.masterdata.storage.application.port.input.StorageUseCase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Exame de sangue feito fora (spec parte 2): a IA lê o documento e propõe os valores para o
 * profissional conferir; depois dos valores confirmados, a IA escreve um parecer (hipóteses a
 * investigar, nunca diagnóstico). Nada entra no exame sem a confirmação do profissional.
 */
@Service
public class LabDocumentService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(LabDocumentService.class);

    private static final java.util.regex.Pattern NUMBER = java.util.regex.Pattern.compile("\\d+(?:[.,]\\d+)?");

    static final Set<String> ACCEPTED = Set.of("application/pdf", "image/jpeg", "image/png", "image/webp");
    static final long MAX_BYTES = 15L * 1024 * 1024;

    public record ExtractedLab(String markerCode, String label, BigDecimal value, String unit, String sourceLabel,
                               String referenceText, Double confidence) {
    }

    public record UnmatchedLab(String sourceLabel, String value, String unit) {
    }

    public record LabExtraction(UUID documentId, LocalDate collectedOn, List<ExtractedLab> results,
                                List<UnmatchedLab> unmatched, String warning, String status) {
        LabExtraction(UUID documentId, LocalDate collectedOn, List<ExtractedLab> results, List<UnmatchedLab> unmatched,
                      String warning) {
            this(documentId, collectedOn, results, unmatched, warning, "DONE");
        }

        LabExtraction withStatus(String s) {
            return new LabExtraction(documentId, collectedOn, results, unmatched, warning, s);
        }
    }

    public record LabOpinionView(String opinion, java.time.Instant generatedAt) {
    }

    private final AssessmentService core;
    private final CatalogRepository catalog;
    private final StorageUseCase storage;
    private final ObjectProvider<AiMediaProvider> media;
    private final ObjectProvider<AiProvider> text;
    private final TrichologyAccess access;
    private final AssessmentAnamnesisLinks links;
    private final ObjectMapper mapper;
    private LabExtractionWorker worker;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setWorker(@org.springframework.context.annotation.Lazy LabExtractionWorker worker) {
        this.worker = worker;
    }

    public LabDocumentService(AssessmentService core, CatalogRepository catalog, StorageUseCase storage,
                              ObjectProvider<AiMediaProvider> media, ObjectProvider<AiProvider> text,
                              TrichologyAccess access, AssessmentAnamnesisLinks links, ObjectMapper mapper) {
        this.core = core;
        this.catalog = catalog;
        this.storage = storage;
        this.media = media;
        this.text = text;
        this.access = access;
        this.links = links;
        this.mapper = mapper;
    }

    /** Guarda o documento nos arquivos do paciente e devolve os valores lidos (sem gravar no exame). */
    public LabExtraction extract(UUID companyId, UUID contactId, UUID assessmentId, String fileName,
                                 String contentType, byte[] data, UUID userId) {
        AssessmentDetail detail = core.get(companyId, contactId, assessmentId);
        if (data == null || data.length == 0) {
            throw new TrichologyValidationException("Envie o arquivo do exame.");
        }
        if (data.length > MAX_BYTES) {
            throw new TrichologyValidationException("Arquivo maior que 15 MB.");
        }
        String type = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        if (!ACCEPTED.contains(type)) {
            throw new TrichologyValidationException("Envie PDF, JPG, PNG ou WEBP.");
        }
        UUID documentId = storage.uploadForContact(companyId, contactId,
                fileName == null || fileName.isBlank() ? "exame-laboratorio" : fileName, type, data, userId).id();
        inTenant(companyId, () -> links.saveLabDocument(companyId, assessmentId, documentId));
        String sex = String.valueOf(detail.quizAnswers() == null ? "" : detail.quizAnswers().getOrDefault("sex", ""));
        if (worker == null) {
            return read(companyId, documentId, type, data, sex);
        }
        // A IA pode passar do tempo do gateway: lê em segundo plano e a tela consulta o resultado.
        inTenant(companyId, () -> links.saveLabExtraction(companyId, assessmentId, "PENDING", null));
        worker.run(companyId, assessmentId, documentId, type, data, sex);
        return new LabExtraction(documentId, null, List.of(), List.of(), null, "PENDING");
    }

    /** Resultado da última leitura (PENDING enquanto a IA lê). */
    public LabExtraction extraction(UUID companyId, UUID contactId, UUID assessmentId) {
        core.get(companyId, contactId, assessmentId);
        TenantContext.setCompanyId(companyId);
        try {
            var stored = links.labExtraction(companyId, assessmentId);
            if (stored == null || stored.status() == null) {
                return new LabExtraction(null, null, List.of(), List.of(), null, "NONE");
            }
            if (stored.json() == null) {
                return new LabExtraction(stored.documentId(), null, List.of(), List.of(), null, stored.status());
            }
            return mapper.readValue(stored.json(), LabExtraction.class).withStatus(stored.status());
        } catch (Exception e) {
            return new LabExtraction(null, null, List.of(), List.of(),
                    "Não foi possível ler o documento. Lance os valores manualmente.", "FAILED");
        } finally {
            TenantContext.clear();
        }
    }

    /** Chamado pelo worker assíncrono: lê com a IA e grava o resultado. */
    void readAndStore(UUID companyId, UUID assessmentId, UUID documentId, String type, byte[] data, String sex) {
        LabExtraction result;
        try {
            result = read(companyId, documentId, type, data, sex);
        } catch (RuntimeException e) {
            log.warn("Leitura do exame {} falhou antes da IA: {} {}", assessmentId, e.getClass().getSimpleName(),
                    e.getMessage());
            result = new LabExtraction(documentId, null, List.of(), List.of(),
                    "Não foi possível ler o documento. Lance os valores manualmente.", "FAILED");
        }
        String status = result.results().isEmpty() && result.warning() != null
                && result.warning().startsWith("Não foi possível") ? "FAILED" : "DONE";
        String json;
        try {
            json = mapper.writeValueAsString(result.withStatus(status));
        } catch (Exception e) {
            json = null;
        }
        String saved = json;
        inTenant(companyId, () -> links.saveLabExtraction(companyId, assessmentId, status, saved));
    }

    private LabExtraction read(UUID companyId, UUID documentId, String type, byte[] data, String sex) {
        AiMediaProvider ai = media.getIfAvailable();
        if (ai == null || !access.aiEnabled()) {
            return new LabExtraction(documentId, null, List.of(), List.of(),
                    "Leitura automática indisponível. Lance os valores manualmente.");
        }
        // Sem core.inTenant: no worker assíncrono não há usuário logado para a checagem de acesso
        // (o acesso já foi conferido no envio); basta o tenant para o RLS.
        List<Marker> markers;
        TenantContext.setCompanyId(companyId);
        try {
            markers = catalog.markers(companyId).stream().filter(Marker::active).toList();
        } finally {
            TenantContext.clear();
        }
        // PDF digital: o texto do próprio arquivo é a fonte; a IA só organiza e cada valor é conferido nele.
        String pdfText = "application/pdf".equals(type) ? pdfText(data) : null;
        if (pdfText != null) {
            AiProvider chat = text.getIfAvailable();
            if (chat != null) {
                try {
                    String fromText = chat.chatStructured(new ChatRequest(companyId, null, List.of(
                            new ChatMessage("system", systemPrompt(markers)),
                            new ChatMessage("user", userPrompt() + " Texto extraído do PDF:\n" + pdfText)))
                            .withParams(new GenerationParams(access.textModel(), 0.0, 2500,
                                    Duration.ofSeconds(access.timeoutSeconds())))
                            .withUsage(AiUsageSource.COPILOT, "copilot.lab_document", documentId.toString()));
                    return verify(parse(documentId, fromText, markers, sex), pdfText);
                } catch (RuntimeException e) {
                    log.warn("Leitura do exame pelo texto do PDF falhou: {} {}", e.getClass().getSimpleName(),
                            e.getMessage());
                }
            }
        }
        String json;
        try {
            json = ai.analyzeImageJson(data, type, systemPrompt(markers), userPrompt(), access.visionModel(), 2500)
                    .json();
            log.info("Leitura do exame: resposta da IA com {} caracteres", json == null ? 0 : json.length());
        } catch (RuntimeException e) {
            log.warn("Leitura do exame (modo JSON) falhou: {} {}", e.getClass().getSimpleName(), e.getMessage());
            try {
                // Plano B: leitura de mídia comum (aceita PDF) e o JSON vem no texto.
                json = extractJson(ai.describe(data, type, "exame.pdf",
                        systemPrompt(markers) + System.lineSeparator() + userPrompt()));
            } catch (RuntimeException ex) {
                log.warn("Leitura do exame (texto) falhou: {} {}", ex.getClass().getSimpleName(), ex.getMessage());
                return new LabExtraction(documentId, null, List.of(), List.of(),
                        "Não foi possível ler o documento. Lance os valores manualmente.");
            }
        }
        LabExtraction first = parse(documentId, json, markers, sex);
        if (pdfText == null && !first.results().isEmpty()) {
            // Foto ou PDF escaneado: segunda leitura independente para conferir os números.
            try {
                String again = ai.analyzeImageJson(data, type, systemPrompt(markers),
                        userPrompt() + " Leia linha por linha, com atenção a cada dígito.", access.visionModel(), 2500)
                        .json();
                return verify(crossCheck(first, parse(documentId, again, markers, sex)), null);
            } catch (RuntimeException e) {
                log.warn("Segunda leitura do exame falhou: {} {}", e.getClass().getSimpleName(), e.getMessage());
            }
        }
        return verify(first, pdfText);
    }

    /**
     * Junta duas leituras: valor igual nas duas mantém a confiança; divergente fica com 0.4
     * (a tela pede conferência); o que só uma leitura achou entra com 0.6.
     */
    static LabExtraction crossCheck(LabExtraction a, LabExtraction b) {
        Map<String, ExtractedLab> other = new LinkedHashMap<>();
        b.results().forEach(r -> other.putIfAbsent(r.markerCode(), r));
        List<ExtractedLab> out = new ArrayList<>();
        for (ExtractedLab r : a.results()) {
            ExtractedLab o = other.remove(r.markerCode());
            double conf = r.confidence() == null ? 0.5 : r.confidence();
            if (o == null) {
                conf = Math.min(conf, 0.6);
            } else if (o.value() == null || r.value() == null || o.value().compareTo(r.value()) != 0) {
                conf = 0.4;
            }
            out.add(withConfidence(r, conf));
        }
        other.values().forEach(o -> out.add(withConfidence(o, Math.min(o.confidence() == null ? 0.5 : o.confidence(), 0.6))));
        return new LabExtraction(a.documentId(), a.collectedOn() != null ? a.collectedOn() : b.collectedOn(),
                out, a.unmatched(), a.warning());
    }

    private static ExtractedLab withConfidence(ExtractedLab r, double conf) {
        return new ExtractedLab(r.markerCode(), r.label(), r.value(), r.unit(), r.sourceLabel(), r.referenceText(),
                conf);
    }

    /** Texto do PDF (camada de texto), ou {@code null} se for escaneado/ilegível. */
    static String pdfText(byte[] data) {
        try {
            com.lowagie.text.pdf.PdfReader reader = new com.lowagie.text.pdf.PdfReader(data);
            try {
                com.lowagie.text.pdf.parser.PdfTextExtractor ex =
                        new com.lowagie.text.pdf.parser.PdfTextExtractor(reader);
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i <= Math.min(reader.getNumberOfPages(), 10); i++) {
                    sb.append(ex.getTextFromPage(i)).append('\n');
                }
                String t = sb.toString().trim();
                return t.replaceAll("[^0-9]", "").length() >= 3 && t.length() >= 40 ? t : null;
            } finally {
                reader.close();
            }
        } catch (Exception | LinkageError e) {
            return null;
        }
    }

    /**
     * Confiança honesta: com texto do PDF, valor que não aparece na linha do exame cai para 0.5;
     * sem texto (foto/escaneado) a leitura nunca passa de 0.9, para o "100%" não enganar.
     */
    static LabExtraction verify(LabExtraction e, String pdfText) {
        if (e.results() == null || e.results().isEmpty()) {
            return e;
        }
        List<ExtractedLab> out = new ArrayList<>();
        for (ExtractedLab r : e.results()) {
            double conf = r.confidence() == null ? 0.5 : r.confidence();
            if (pdfText == null) {
                conf = Math.min(conf, 0.9);
            } else {
                conf = foundInText(pdfText, r) ? Math.min(conf, 0.99) : Math.min(conf, 0.5);
            }
            out.add(new ExtractedLab(r.markerCode(), r.label(), r.value(), r.unit(), r.sourceLabel(),
                    r.referenceText(), conf));
        }
        return new LabExtraction(e.documentId(), e.collectedOn(), out, e.unmatched(), e.warning());
    }

    /** O número lido está numa linha do texto que cita o exame (nome do laudo ou do catálogo)? */
    static boolean foundInText(String pdfText, ExtractedLab r) {
        String[] names = {norm(r.sourceLabel()), norm(r.label())};
        for (String line : pdfText.split("\\R")) {
            String n = norm(line);
            for (String name : names) {
                int at = name == null || name.length() < 2 ? -1 : n.indexOf(name);
                if (at < 0) continue;
                // Primeiro número depois do nome é o resultado (os seguintes são a referência).
                java.util.regex.Matcher m = NUMBER.matcher(n.substring(at + name.length()));
                if (m.find()) {
                    BigDecimal v = number(m.group().replace(',', '.'));
                    if (v != null && r.value() != null && v.compareTo(r.value()) == 0) return true;
                }
            }
        }
        return false;
    }

    private static String norm(String s) {
        if (s == null) return null;
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
    }

    /** Recorta o primeiro objeto JSON de uma resposta em texto (com ou sem bloco de código). */
    static String extractJson(String text) {
        if (text == null) {
            return "{}";
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        return start >= 0 && end > start ? text.substring(start, end + 1) : "{}";
    }

    static String systemPrompt(List<Marker> markers) {
        StringBuilder sb = new StringBuilder("""
                Você lê laudos de exames de sangue (PDF ou foto) para um sistema de tricologia.
                Extraia SOMENTE valores que estão escritos no documento; não invente nem calcule.
                Ignore nome, CPF, médico, convênio e qualquer dado pessoal: não os repita.
                Relacione cada resultado a um dos marcadores abaixo pelo código quando for o mesmo exame
                (sinônimos e abreviações contam, ex.: "25-OH vitamina D" = vitamina D); use code null quando
                não houver correspondência. Converta vírgula decimal em ponto.
                Leia o valor na coluna/linha do RESULTADO do paciente, nunca da faixa de referência, de
                resultados anteriores ou da unidade. Copie os dígitos exatamente como estão (não troque a
                ordem, não arredonde). Antes de responder, confira cada valor de novo no documento.
                confidence é a sua certeza de ter lido o número certo: use abaixo de 0.8 quando o texto
                estiver pequeno, borrado, em tabela confusa ou quando houver mais de um número na linha.
                Responda apenas JSON: {"collectedOn":"AAAA-MM-DD ou null","results":[{"code":"...|null",
                "sourceLabel":"nome no laudo","value":"número","unit":"unidade","reference":"faixa do laboratório",
                "confidence":0.0-1.0}]}
                Marcadores (código | nome | unidade):
                """);
        markers.forEach(m -> sb.append(m.code()).append(" | ").append(m.label()).append(" | ")
                .append(m.unit() == null ? "" : m.unit()).append('\n'));
        return sb.toString();
    }

    static String userPrompt() {
        return "Extraia os resultados deste exame laboratorial.";
    }

    LabExtraction parse(UUID documentId, String json, List<Marker> markers, String sex) {
        Map<String, Marker> byCode = new LinkedHashMap<>();
        for (Marker m : markers) {
            if (m.sex() == null || sex == null || sex.isBlank() || m.sex().equalsIgnoreCase(sex)) {
                byCode.putIfAbsent(m.code(), m);
            }
        }
        List<ExtractedLab> results = new ArrayList<>();
        List<UnmatchedLab> unmatched = new ArrayList<>();
        LocalDate collected = null;
        try {
            JsonNode root = mapper.readTree(json == null ? "{}" : json);
            JsonNode c = root.get("collectedOn");
            if (c != null && c.isTextual()) {
                try {
                    collected = LocalDate.parse(c.asText().trim());
                } catch (RuntimeException ignored) {
                    collected = null;
                }
            }
            JsonNode items = root.get("results");
            if (items != null && items.isArray()) {
                for (JsonNode n : items) {
                    String code = n.hasNonNull("code") ? n.get("code").asText().trim() : null;
                    String label = n.hasNonNull("sourceLabel") ? n.get("sourceLabel").asText().trim() : null;
                    String raw = n.hasNonNull("value") ? n.get("value").asText().trim().replace(',', '.') : null;
                    String unit = n.hasNonNull("unit") ? n.get("unit").asText().trim() : null;
                    String ref = n.hasNonNull("reference") ? n.get("reference").asText().trim() : null;
                    Double conf = n.hasNonNull("confidence") ? n.get("confidence").asDouble() : null;
                    BigDecimal value = number(raw);
                    Marker m = code == null ? null : byCode.get(code);
                    if (m != null && value != null && results.stream().noneMatch(r -> r.markerCode().equals(m.code()))) {
                        results.add(new ExtractedLab(m.code(), m.label(), value, unit != null ? unit : m.unit(),
                                label, ref, conf));
                    } else if (label != null || raw != null) {
                        unmatched.add(new UnmatchedLab(label, raw, unit));
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Resposta da IA ilegível na leitura do exame ({}): {}", e.getClass().getSimpleName(),
                    json == null ? "null" : json.substring(0, Math.min(300, json.length())));
            return new LabExtraction(documentId, null, List.of(), List.of(),
                    "Não foi possível ler o documento. Lance os valores manualmente.");
        }
        String warning = results.isEmpty() ? "Nenhum marcador reconhecido. Confira o documento e lance manualmente."
                : null;
        return new LabExtraction(documentId, collected, results, unmatched, warning);
    }

    private static BigDecimal number(String raw) {
        if (raw == null) {
            return null;
        }
        String cleaned = raw.replaceAll("[^0-9.\\-]", "");
        try {
            return cleaned.isEmpty() ? null : new BigDecimal(cleaned);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Parecer da IA sobre os valores já confirmados no exame (com a anamnese como contexto). */
    public LabOpinionView opinion(UUID companyId, UUID contactId, UUID assessmentId, UUID userId) {
        AssessmentDetail d = core.get(companyId, contactId, assessmentId);
        List<LabResult> labs = d.labResults() == null ? List.of() : d.labResults();
        if (labs.isEmpty()) {
            throw new TrichologyValidationException("Confirme os valores do laboratório antes de pedir o parecer.");
        }
        AiProvider ai = text.getIfAvailable();
        if (ai == null || !access.aiEnabled()) {
            throw new TrichologyValidationException("Parecer automático indisponível no momento.");
        }
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("labs", d.rpsSummary() != null ? d.rpsSummary().markers() : labs);
        input.put("collectedOn", d.labCollectedOn());
        input.put("anamnesis", d.quizAnswers() == null ? Map.of() : d.quizAnswers());
        input.put("chiefComplaint", d.chiefComplaint());
        input.put("alreadyMeasured", labs.stream().map(LabResult::markerCode).distinct().toList());
        List<UnmatchedLab> others = otherExams(companyId, assessmentId);
        if (!others.isEmpty()) {
            input.put("otherExams", others);
        }
        String system = """
                Você é um assistente de tricologia. Escreva um parecer curto (até 8 frases) sobre os exames
                laboratoriais fornecidos para o profissional revisar: aponte valores fora da faixa ou no limite
                e o que podem significar para a queda/afinamento capilar, como hipóteses a investigar.
                Não afirme diagnóstico, não prescreva medicamentos nem doses. Se faltar exame relevante,
                diga qual vale pedir — mas NUNCA sugira pedir um exame que já está em "labs" ou em
                "alreadyMeasured" (já foi dosado; comente o valor). "otherExams" são resultados do mesmo laudo fora do catálogo de tricologia
                (sem faixa calculada): comente só os que tiverem relação com a queda capilar, usando a faixa usual
                do exame. Use só os dados fornecidos. Português do Brasil.
                Responda apenas JSON: {"opinion":"..."}""";
        String opinion;
        try {
            String json = ai.chatStructured(new ChatRequest(companyId, userId, List.of(
                    new ChatMessage("system", system),
                    new ChatMessage("user", mapper.writeValueAsString(input))))
                    .withParams(new GenerationParams(access.textModel(), 0.2, 900,
                            Duration.ofSeconds(access.timeoutSeconds())))
                    .withUsage(AiUsageSource.COPILOT, "copilot.lab_opinion", assessmentId.toString()));
            JsonNode node = mapper.readTree(json).get("opinion");
            opinion = node == null ? null : node.asText().trim();
        } catch (Exception e) {
            throw new TrichologyValidationException("Não foi possível gerar o parecer agora. Tente novamente.");
        }
        if (opinion == null || opinion.isBlank()) {
            throw new TrichologyValidationException("Não foi possível gerar o parecer agora. Tente novamente.");
        }
        String saved = opinion;
        inTenant(companyId, () -> links.saveLabOpinion(companyId, assessmentId, saved));
        return new LabOpinionView(saved, java.time.Instant.now());
    }

    /** Itens do último exame enviado que ficaram fora do catálogo (com valor), para o parecer. */
    List<UnmatchedLab> otherExams(UUID companyId, UUID assessmentId) {
        TenantContext.setCompanyId(companyId);
        try {
            var stored = links.labExtraction(companyId, assessmentId);
            if (stored == null || stored.json() == null || !"DONE".equals(stored.status())) {
                return List.of();
            }
            LabExtraction e = mapper.readValue(stored.json(), LabExtraction.class);
            return e.unmatched() == null ? List.of() : e.unmatched().stream()
                    .filter(u -> u.value() != null && !u.value().isBlank() && !"null".equalsIgnoreCase(u.value()))
                    .limit(40).toList();
        } catch (Exception e) {
            return List.of();
        } finally {
            TenantContext.clear();
        }
    }

    private static void inTenant(UUID companyId, Runnable r) {
        TenantContext.setCompanyId(companyId);
        try {
            r.run();
        } finally {
            TenantContext.clear();
        }
    }
}
