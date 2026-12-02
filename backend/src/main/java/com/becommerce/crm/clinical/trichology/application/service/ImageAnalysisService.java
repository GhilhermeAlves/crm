package com.becommerce.crm.clinical.trichology.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiMediaProvider;
import com.becommerce.crm.automation.ai.application.port.output.AiMediaProvider.VisionJsonResult;
import com.becommerce.crm.clinical.trichology.application.port.out.TrichologyRepositories.AiRun;
import com.becommerce.crm.clinical.trichology.application.port.out.TrichologyRepositories.AiRunRepository;
import com.becommerce.crm.clinical.trichology.application.port.out.TrichologyRepositories.AssessmentImageRepository;
import com.becommerce.crm.clinical.trichology.application.port.out.TrichologyRepositories.AssessmentRepository;
import com.becommerce.crm.clinical.trichology.application.port.out.TrichologyRepositories.CatalogRepository;
import com.becommerce.crm.clinical.trichology.application.service.AssessmentService.ImageLinkedEvent;
import com.becommerce.crm.clinical.trichology.domain.AssessmentImage;
import com.becommerce.crm.clinical.trichology.domain.CaptureProtocol;
import com.becommerce.crm.clinical.trichology.domain.CatalogItems.FindingCatalogItem;
import com.becommerce.crm.clinical.trichology.domain.Finding;
import com.becommerce.crm.clinical.trichology.domain.GuardrailValidator;
import com.becommerce.crm.clinical.trichology.domain.TrichologyAssessment;
import com.becommerce.crm.clinical.trichoscopy.application.port.out.TrichoscopyRepository;
import com.becommerce.crm.clinical.trichoscopy.domain.PatientTrichoscopyImage;
import com.becommerce.crm.masterdata.storage.application.dto.StorageDownload;
import com.becommerce.crm.masterdata.storage.application.port.input.StorageUseCase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Pré-análise de cada foto pelo modelo de visão (doc v1.2, seção 3.2). Roda
 * depois do commit, fora da requisição; a foto continua salva se a IA falhar
 * ({@code ai_status = FAILED}) e pode ser reprocessada. Ao provedor vão só a
 * imagem e contexto mínimo — nunca nome, CPF ou outro identificador.
 */
@Service
public class ImageAnalysisService {

    static final String PROMPT_VERSION = "img-3";
    private static final Logger log = LoggerFactory.getLogger(ImageAnalysisService.class);
    private static final int MAX_TOKENS = 1800;

    /**
     * Condições que a IA pode levantar como hipótese a investigar, com os sinais tricoscópicos
     * típicos. Lista fechada: qualquer outra é descartada. Não é diagnóstico.
     */
    static final Map<String, String> HYPOTHESES = hypotheses();

    private static Map<String, String> hypotheses() {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Alopecia androgenética", "variação de diâmetro > 20%, miniaturização, unidades com fio único, halo peripilar, pontos amarelos no topo");
        h.put("Eflúvio telógeno", "fios em recrescimento curtos, óstios vazios, densidade difusamente reduzida sem variação de diâmetro marcada");
        h.put("Eflúvio anágeno", "fios quebrados e afilados, pontos pretos, queda abrupta e difusa");
        h.put("Alopecia areata", "pontos amarelos, pontos pretos, pelos em ponto de exclamação, pelos cadavéricos, pelos velus em recrescimento");
        h.put("Tricotilomania", "fios quebrados em comprimentos diferentes, pelos em chama, pelos enrolados, pontos pretos, sem pontos amarelos");
        h.put("Alopecia por tração", "perda na margem frontal/temporal, sinal da franja, cilindros peripilares, fios quebrados");
        h.put("Tinea capitis", "pelos em vírgula ou saca-rolhas, fios quebrados e distróficos, descamação, pústulas");
        h.put("Alopecia sifilítica", "áreas em 'roído de traça' com fios quebrados e pontos pretos, eritema discreto");
        h.put("Síndrome do anágeno frouxo", "fios de calibre normal facilmente destacáveis, pontas irregulares, densidade baixa difusa");
        h.put("Alopecia triangular temporal", "pelos velus na área temporal, óstios preservados, sem inflamação");
        h.put("Líquen plano pilar", "descamação perifolicular tubular, eritema perifolicular, perda de óstios, áreas brancas");
        h.put("Alopecia frontal fibrosante", "perda de óstios na linha de implantação, descamação perifolicular discreta, fios terminais isolados");
        h.put("Alopecia fibrosante de padrão", "sinais de alopecia androgenética com descamação e eritema perifolicular, perda de óstios");
        h.put("Lúpus discoide", "áreas brancas cicatriciais, tampões foliculares, vasos arboriformes grossos, pontos azul-acinzentados, pontos vermelhos");
        h.put("Alopecia cicatricial centrífuga central", "halo peripilar branco-acinzentado no vértice, perda de óstios, fios isolados");
        h.put("Pseudopelada de Brocq", "áreas brancas lisas sem óstios e sem inflamação");
        h.put("Foliculite decalvante", "tufos de fios (politriquia), pústulas foliculares, crostas, eritema, áreas cicatriciais");
        h.put("Celulite dissecante", "pontos amarelos grandes com fios, nódulos/flutuação, pústulas, áreas sem óstios");
        h.put("Acne queloidiana da nuca", "pápulas e pústulas foliculares na nuca, tufos de fios, áreas fibróticas");
        h.put("Dermatose pustular erosiva", "erosões, crostas, ausência de óstios, pele atrófica com vasos");
        h.put("Dermatite seborreica", "escamas amareladas gordurosas, eritema difuso, vasos arboriformes finos");
        h.put("Psoríase do couro cabeludo", "escamas brancas/prateadas espessas, pontos vermelhos, vasos glomerulares ou em alça");
        h.put("Pitiríase amiantácea", "escamas espessas aderidas que envolvem os fios em blocos");
        h.put("Dermatite atópica", "eritema, descamação fina, escoriações, sem padrão folicular");
        h.put("Dermatite de contato/irritativa", "eritema difuso, descamação fina, crostas/exsudato, sem padrão folicular");
        h.put("Foliculite bacteriana", "pústulas foliculares centradas no fio, eritema perifolicular");
        h.put("Pediculose", "lêndeas aderidas aos fios, escoriações");
        h.put("Tricorrexe nodosa", "nódulos claros ao longo da haste com pontas em 'pincel'");
        h.put("Dano à haste (química/térmica)", "fios quebrados no comprimento, pontas partidas, tricorrexe nodosa");
        h.put("Moniletrix", "haste com estreitamentos regulares (contas de colar)");
        h.put("Pili torti", "haste torcida sobre o próprio eixo, fios quebrados curtos");
        h.put("Lesão a investigar (ceratose actínica/neoplasia)", "área pigmentada atípica, pontos azul-acinzentados, vasos irregulares, ulceração — encaminhar");
        return java.util.Collections.unmodifiableMap(h);
    }

    private final AssessmentRepository assessments;
    private final AssessmentImageRepository images;
    private final CatalogRepository catalog;
    private final AiRunRepository aiRuns;
    private final TrichoscopyRepository photos;
    private final StorageUseCase storage;
    private final ObjectProvider<AiMediaProvider> provider;
    private final TrichologyAccess access;
    private final ObjectMapper mapper;
    private final TransactionTemplate tx;
    private final Clock clock;

    public ImageAnalysisService(AssessmentRepository assessments, AssessmentImageRepository images,
                                CatalogRepository catalog, AiRunRepository aiRuns, TrichoscopyRepository photos,
                                StorageUseCase storage, ObjectProvider<AiMediaProvider> provider,
                                TrichologyAccess access, ObjectMapper mapper, PlatformTransactionManager txManager,
                                Clock clock) {
        this.assessments = assessments;
        this.images = images;
        this.catalog = catalog;
        this.aiRuns = aiRuns;
        this.photos = photos;
        this.storage = storage;
        this.provider = provider;
        this.access = access;
        this.mapper = mapper;
        this.tx = new TransactionTemplate(txManager);
        this.clock = clock;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onImageLinked(ImageLinkedEvent event) {
        try {
            analyze(event.companyId(), event.contactId(), event.assessmentId(), event.assessmentImageId(),
                    event.userId());
        } catch (RuntimeException e) {
            log.warn("Pré-análise tricológica falhou para a imagem {}: {}", event.assessmentImageId(),
                    e.getClass().getSimpleName());
        }
    }

    void analyze(UUID companyId, UUID contactId, UUID assessmentId, UUID assessmentImageId, UUID userId) {
        AiMediaProvider ai = provider.getIfAvailable();
        Context ctx = inTenant(companyId, () -> tx.execute(status -> prepare(companyId, contactId, assessmentId,
                assessmentImageId, ai != null)));
        if (ctx == null || ai == null) {
            return;
        }
        String sha = sha256(ctx.image().data());
        long started = System.nanoTime();
        VisionJsonResult result = null;
        RuntimeException failure = null;
        for (int attempt = 0; attempt <= access.maxRetries() && result == null; attempt++) {
            try {
                result = ai.analyzeImageJson(ctx.image().data(), ctx.image().contentType(), systemPrompt(ctx),
                        userPrompt(ctx), access.imageVisionModel(), MAX_TOKENS);
            } catch (RuntimeException e) {
                failure = e;
            }
        }
        int latency = (int) ((System.nanoTime() - started) / 1_000_000);
        VisionJsonResult done = result;
        RuntimeException error = failure;
        inTenant(companyId, () -> tx.execute(status -> {
            AssessmentImage image = images.findImage(companyId, assessmentImageId).orElseThrow();
            Instant now = clock.instant();
            if (done == null) {
                images.save(image.withAiStatus(AssessmentImage.AI_FAILED, now));
                aiRuns.save(run(ctx, sha, null, "FAILED", error == null ? "NO_RESPONSE"
                        : error.getClass().getSimpleName(), latency, userId, now));
                return null;
            }
            Parsed parsed = parse(done.json(), ctx.catalogCodes(), ctx.labels());
            images.save(image.withAnalysis(parsed.quality(), parsed.findings(), parsed.estimates(), parsed.notes(),
                    now));
            aiRuns.save(run(ctx, sha, done, parsed.violations().isEmpty() ? "OK" : "BLOCKED",
                    parsed.violations().isEmpty() ? null : "GUARDRAIL", latency, userId, now));
            return null;
        }));
    }

    private record Context(UUID companyId, UUID assessmentId, UUID assessmentImageId, StorageDownload image,
                           String regionLabel, String magnification, Map<String, Object> quiz,
                           String chiefComplaint, Set<String> catalogCodes, Map<String, String> labels) {
    }

    record Parsed(String quality, List<Finding> findings, Map<String, BigDecimal> estimates, String notes,
                  List<String> violations) {
    }

    private Context prepare(UUID companyId, UUID contactId, UUID assessmentId, UUID assessmentImageId,
                            boolean providerAvailable) {
        AssessmentImage image = images.findInAssessment(companyId, assessmentId, assessmentImageId).orElse(null);
        TrichologyAssessment assessment = assessments.find(companyId, contactId, assessmentId).orElse(null);
        if (image == null || assessment == null || assessment.getStatus().isFinal()
                || !AssessmentImage.AI_PENDING.equals(image.aiStatus())) {
            return null;
        }
        Instant now = clock.instant();
        if (!providerAvailable || !access.aiEnabled()) {
            images.save(image.withAiStatus(AssessmentImage.AI_SKIPPED, now));
            return null;
        }
        PatientTrichoscopyImage photo = photos.findByIdAndCompanyIdAndContactId(image.imageId(), companyId, contactId)
                .orElse(null);
        if (photo == null) {
            images.save(image.withAiStatus(AssessmentImage.AI_FAILED, now));
            return null;
        }
        images.save(image.withAiStatus(AssessmentImage.AI_RUNNING, now));
        StorageDownload download = storage.download(companyId, photo.getStorageObjectId());
        TenantContext.setCompanyId(companyId); // download() limpa o contexto no fim
        String region = catalog.protocol(companyId, assessment.state().protocolId())
                .flatMap(p -> p.region(image.regionCode())).map(CaptureProtocol.Region::label)
                .orElse(image.regionCode());
        List<FindingCatalogItem> items = catalog.findings(companyId).stream().filter(FindingCatalogItem::active)
                .toList();
        Map<String, String> labels = new LinkedHashMap<>();
        items.forEach(f -> labels.put(f.code(), f.label()));
        return new Context(companyId, assessmentId, assessmentImageId, download, region, image.magnification(),
                clinicalAnswers(assessment), assessment.state().chiefComplaint(), labels.keySet(), labels);
    }

    private org.springframework.beans.factory.ObjectProvider<AssessmentService> assessmentService;

    /** Lazy: AssessmentService publica o evento que este serviço consome. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setAssessmentService(org.springframework.beans.factory.ObjectProvider<AssessmentService> provider) {
        this.assessmentService = provider;
    }

    private Map<String, Object> clinicalAnswers(TrichologyAssessment assessment) {
        AssessmentService core = assessmentService == null ? null : assessmentService.getIfAvailable();
        if (core != null) {
            return core.clinicalAnswers(assessment);
        }
        return assessment.state().quizAnswers();
    }

    private String systemPrompt(Context ctx) {
        return systemPrompt(ctx.labels());
    }

    /** Prompt do modelo de visão; separado para o teste garantir que monta sem erro de formatação. */
    static String systemPrompt(Map<String, String> labels) {
        String catalogList = labels.entrySet().stream()
                .map(e -> "- " + e.getKey() + ": " + e.getValue()).collect(Collectors.joining("\n"));
        return """
                Você apoia um profissional de tricologia na leitura de uma imagem de tricoscopia.
                Descreva apenas o que é visível na imagem. Não dê diagnóstico, não sugira tratamento.
                Use SOMENTE os códigos de achado desta lista (qualquer outro será descartado):
                %s

                Hipóteses a investigar: você pode levantar até 3 condições, SOMENTE desta lista (nome
                exatamente como está), quando os sinais visíveis combinarem com os sinais típicos.
                São suposições para o profissional conferir, não diagnóstico:
                %s

                Responda apenas com um objeto JSON neste formato:
                {"imageQuality":"OK|BLURRED|DARK|GLARE",
                 "findings":[{"code":"CODIGO","severity":"MILD|MODERATE|SEVERE","confidence":0.0,
                              "evidence":"o que aparece na imagem"}],
                 "estimates":{"hairDensityPerCm2":null,"thinHairPercent":null,
                              "singleHairFollicularUnitsPercent":null,"meanShaftDiameterMicrons":null},
                 "scalpDescription":"como está o couro cabeludo nesta imagem (pele, fios, óstios, vasos, escamas)",
                 "hypotheses":[{"condition":"nome da lista","likelihood":"LOW|MEDIUM|HIGH",
                                "signs":"sinais desta imagem que apoiam"}],
                 "notes":"texto curto em português"}
                Regras: se a imagem estiver desfocada, escura ou com reflexo, informe a qualidade e
                devolva findings vazio.
                Medidas (estimativas para o profissional conferir; não invente quando não der para ver):
                - thinHairPercent: percentual de fios finos (< 30 µm, visivelmente mais finos) entre os fios do campo.
                - singleHairFollicularUnitsPercent: percentual de óstios com um único fio entre os óstios com fio.
                  Essas duas são proporções e não dependem da escala: estime sempre que os fios forem visíveis.
                - hairDensityPerCm2: conte os fios do campo e divida pela área do campo conforme o aumento
                  (10x ≈ 1,0 cm²; 20x ≈ 0,25 cm²; 50x ≈ 0,04 cm²; 70x ≈ 0,02 cm²). Sem aumento informado,
                  use 20x e diga em notes que a densidade assume 20x.
                - meanShaftDiameterMicrons: só com aumento informado de 50x ou mais; senão null.
                confidence de 0 a 1. Em imagem ruim, hypotheses vazio.""".formatted(catalogList,
                HYPOTHESES.entrySet().stream().map(e -> "- " + e.getKey() + ": " + e.getValue())
                        .collect(Collectors.joining("\n")));
    }

    private String userPrompt(Context ctx) {
        Map<String, Object> quiz = ctx.quiz() == null ? Map.of() : ctx.quiz();
        return "Região: " + ctx.regionLabel()
                + "\nMagnificação: " + (ctx.magnification() == null ? "não informada" : ctx.magnification())
                + "\nSexo: " + quiz.getOrDefault("sex", "não informado")
                + "\nFaixa de idade: " + quiz.getOrDefault("age_range", "não informada")
                + "\nPadrão relatado: " + quiz.getOrDefault("pattern", "não informado")
                + "\nQueixa principal: " + (ctx.chiefComplaint() == null ? "não informada"
                : truncate(ctx.chiefComplaint(), 300));
    }

    /** Converte a resposta e aplica o guardrail: só catálogo, sem achados em imagem ruim, estimativas plausíveis. */
    Parsed parse(String json, Set<String> catalogCodes, Map<String, String> labels) {
        List<String> violations = new ArrayList<>();
        JsonNode root;
        try {
            root = mapper.readTree(json == null || json.isBlank() ? "{}" : json);
        } catch (Exception e) {
            return new Parsed(null, List.of(), Map.of(), null, List.of("Resposta da IA não é JSON válido."));
        }
        String quality = root.path("imageQuality").asText("OK");
        if (!Set.of("OK", "BLURRED", "DARK", "GLARE").contains(quality)) {
            quality = "OK";
        }
        List<Finding> proposed = new ArrayList<>();
        for (JsonNode f : root.path("findings")) {
            Double confidence = f.hasNonNull("confidence") ? f.get("confidence").asDouble() : null;
            String severity = f.path("severity").asText(null);
            proposed.add(new Finding(f.path("code").asText(null), null, severity, confidence,
                    truncate(f.path("evidence").asText(null), 500), Finding.SOURCE_AI));
        }
        violations.addAll(GuardrailValidator.validateFindings(proposed, catalogCodes, quality));
        List<Finding> findings = "OK".equals(quality) ? proposed.stream()
                .filter(f -> catalogCodes.contains(f.code()))
                .filter(f -> f.confidence() == null || (f.confidence() >= 0 && f.confidence() <= 1))
                .map(f -> new Finding(f.code(), labels.get(f.code()),
                        Set.of("MILD", "MODERATE", "SEVERE").contains(f.severity()) ? f.severity() : null,
                        f.confidence(), f.evidence(), Finding.SOURCE_AI))
                .toList() : List.of();
        Map<String, BigDecimal> estimates = new LinkedHashMap<>();
        if ("OK".equals(quality)) {
            root.path("estimates").fields().forEachRemaining(e -> {
                if (e.getValue().isNumber()) {
                    BigDecimal value = e.getValue().decimalValue();
                    if (GuardrailValidator.plausible(e.getKey(), value)) {
                        estimates.put(e.getKey(), value);
                    } else {
                        violations.add("Estimativa fora da faixa descartada: " + e.getKey());
                    }
                }
            });
        }
        return new Parsed(quality, findings, estimates, composeNotes(root, quality), violations);
    }

    /**
     * Texto da IA para o profissional: descrição do couro cabeludo, hipóteses (só da lista
     * fechada) e observações. Fica em ai_notes, que a revisão da foto já mostra.
     */
    String composeNotes(JsonNode root, String quality) {
        List<String> parts = new ArrayList<>();
        String description = blankToNull(root.path("scalpDescription").asText(null));
        if (description != null) {
            parts.add("Couro cabeludo: " + truncate(description, 800));
        }
        if ("OK".equals(quality)) {
            List<String> hyp = new ArrayList<>();
            for (JsonNode h : root.path("hypotheses")) {
                String condition = h.path("condition").asText("");
                if (!HYPOTHESES.containsKey(condition) || hyp.size() >= 3) {
                    continue;
                }
                String level = switch (h.path("likelihood").asText("")) {
                    case "HIGH" -> "alta";
                    case "MEDIUM" -> "média";
                    default -> "baixa";
                };
                String signs = blankToNull(h.path("signs").asText(null));
                hyp.add(condition + " (compatibilidade " + level + ")"
                        + (signs == null ? "" : ": " + truncate(signs, 300)));
            }
            if (!hyp.isEmpty()) {
                parts.add("Hipóteses a investigar (não é diagnóstico): " + String.join("; ", hyp) + ".");
            }
        }
        String notes = blankToNull(root.path("notes").asText(null));
        if (notes != null) {
            parts.add(truncate(notes, 600));
        }
        return parts.isEmpty() ? null : String.join("\n", parts);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() || "null".equals(value) ? null : value.trim();
    }

    private AiRun run(Context ctx, String sha, VisionJsonResult result, String status, String error, int latency,
                      UUID userId, Instant now) {
        return new AiRun(UUID.randomUUID(), ctx.companyId(), ctx.assessmentId(), ctx.assessmentImageId(),
                "IMAGE_ANALYSIS", result == null ? access.imageVisionModel() : result.model(), PROMPT_VERSION, sha,
                result == null ? null : result.inputTokens(), result == null ? null : result.outputTokens(), status,
                error, latency, userId, now);
    }

    private static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    private <T> T inTenant(UUID companyId, Supplier<T> work) {
        try {
            TenantContext.setCompanyId(companyId);
            return work.get();
        } finally {
            TenantContext.clear();
        }
    }
}
