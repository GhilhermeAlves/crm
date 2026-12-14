package com.becommerce.crm.automation.ai.infrastructure.openai;

import com.becommerce.crm.automation.ai.application.service.OpenAiKeyResolver;
import com.becommerce.crm.automation.ai.application.port.output.AiMediaProvider;
import com.becommerce.crm.automation.ai.application.service.AiBudgetGuardService;
import com.becommerce.crm.automation.ai.application.service.AiUsageRecorder;
import com.becommerce.crm.automation.ai.domain.AiProviderException;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Mídia via OpenAI (mesma chave do chat): transcrição ({@code /v1/audio/transcriptions}),
 * leitura de imagem/PDF ({@code /v1/chat/completions} com conteúdo multimodal) e
 * voz ({@code /v1/audio/speech}, saída opus). Nunca loga conteúdo nem a chave.
 */
@Component
public class OpenAiMediaProvider implements AiMediaProvider {

    private static final Logger log = LoggerFactory.getLogger(OpenAiMediaProvider.class);

    private final RestClient restClient;
    private final OpenAiKeyResolver keys;
    private final String transcribeModel;
    private final String visionModel;
    private final String speechModel;
    private final String speechVoice;
    private final AiUsageRecorder usageRecorder;
    private final AiBudgetGuardService budgetGuard;

    @Autowired
    public OpenAiMediaProvider(
            RestClient.Builder restClientBuilder,
            @Value("${app.ai.openai.base-url:https://api.openai.com}") String baseUrl,
            OpenAiKeyResolver keys,
            @Value("${app.ai.media.transcribe-model:gpt-4o-mini-transcribe}") String transcribeModel,
            @Value("${app.ai.media.vision-model:gpt-4o-mini}") String visionModel,
            @Value("${app.ai.media.speech-model:gpt-4o-mini-tts}") String speechModel,
            @Value("${app.ai.media.speech-voice:shimmer}") String speechVoice,
            AiUsageRecorder usageRecorder,
            AiBudgetGuardService budgetGuard) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(90));
        this.restClient = restClientBuilder.baseUrl(baseUrl).requestFactory(factory).build();
        this.keys = keys;
        this.transcribeModel = transcribeModel;
        this.visionModel = visionModel;
        this.speechModel = speechModel;
        this.speechVoice = speechVoice;
        this.usageRecorder = usageRecorder;
        this.budgetGuard = budgetGuard;
    }

    @Override
    public String transcribe(byte[] audio, String mimeType) {
        String apiKey = keys.resolve(TenantContext.getCompanyId());
        guard("media.transcribe");
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", new ByteArrayResource(audio) {
            @Override
            public String getFilename() {
                return "audio." + audioExtension(mimeType);
            }
        });
        form.add("model", transcribeModel);
        form.add("language", "pt");
        form.add("response_format", "json");
        Map<?, ?> response = call(() -> restClient.post().uri("/v1/audio/transcriptions")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(form)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw new AiProviderException("Transcrição HTTP " + res.getStatusCode().value(), false);
                })
                .body(Map.class));
        recordUsage(transcribeModel, "media.transcribe", response, null);
        Object text = response != null ? response.get("text") : null;
        return text == null ? "" : String.valueOf(text).trim();
    }

    @Override
    public String describe(byte[] content, String mimeType, String fileName, String instruction) {
        String apiKey = keys.resolve(TenantContext.getCompanyId());
        guard("media.describe");
        String dataUrl = "data:" + mimeType + ";base64," + Base64.getEncoder().encodeToString(content);
        Map<String, Object> mediaPart = mimeType != null && mimeType.startsWith("image/")
                ? Map.of("type", "image_url", "image_url", Map.of("url", dataUrl))
                : Map.of("type", "file", "file", Map.of(
                        "filename", fileName != null && !fileName.isBlank() ? fileName : "documento.pdf",
                        "file_data", dataUrl));
        Map<String, Object> body = Map.of(
                "model", visionModel,
                "max_tokens", 2000,
                "messages", List.of(Map.of("role", "user", "content", List.of(
                        Map.of("type", "text", "text", instruction), mediaPart))));
        Map<?, ?> response = call(() -> restClient.post().uri("/v1/chat/completions")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw new AiProviderException("Leitura de mídia HTTP " + res.getStatusCode().value(), false);
                })
                .body(Map.class));
        recordUsage(visionModel, "media.describe", response, fileName);
        return firstChoiceContent(response);
    }

    @Override
    public VisionJsonResult analyzeImageJson(byte[] image, String mimeType, String systemPrompt, String userPrompt,
                                             String model, int maxTokens) {
        String apiKey = keys.resolve(TenantContext.getCompanyId());
        guard("media.analyze_image");
        String usedModel = model != null && !model.isBlank() ? model : visionModel;
        String dataUrl = "data:" + mimeType + ";base64," + Base64.getEncoder().encodeToString(image);
        Map<String, Object> body = Map.of(
                "model", usedModel,
                "max_tokens", maxTokens,
                "temperature", 0.1,
                "response_format", Map.of("type", "json_object"),
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", List.of(
                                Map.of("type", "text", "text", userPrompt),
                                mimeType != null && mimeType.startsWith("image/")
                                        ? Map.of("type", "image_url", "image_url", Map.of("url", dataUrl, "detail", "high"))
                                        : Map.of("type", "file", "file", Map.of("filename", "documento.pdf",
                                                "file_data", dataUrl))))));
        Map<?, ?> response = call(() -> restClient.post().uri("/v1/chat/completions")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw new AiProviderException("Análise de imagem HTTP " + res.getStatusCode().value(), false);
                })
                .body(Map.class));
        recordUsage(usedModel, "media.analyze_image", response, null);
        OpenAiUsage.TokenUsage usage = OpenAiUsage.from(response);
        return new VisionJsonResult(firstChoiceContent(response), usedModel,
                usage != null ? usage.inputTokens() : null,
                usage != null ? usage.outputTokens() : null);
    }

    @Override
    public byte[] speech(String text) {
        String apiKey = keys.resolve(TenantContext.getCompanyId());
        guard("media.speech");
        Map<String, Object> body = Map.of(
                "model", speechModel,
                "voice", speechVoice,
                "input", text,
                "response_format", "opus",
                "instructions", "Fale em português do Brasil, com tom acolhedor, natural e calmo, "
                        + "como uma recepcionista simpática de consultório.");
        byte[] audio = call(() -> restClient.post().uri("/v1/audio/speech")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, res) -> {
                    throw new AiProviderException("Voz HTTP " + res.getStatusCode().value(), false);
                })
                .body(byte[].class));
        if (audio == null || audio.length == 0) {
            throw new AiProviderException("Voz: resposta vazia", false);
        }
        recordUsage(speechModel, "media.speech", null, null);
        return audio;
    }

    /**
     * Registra o consumo no ledger central. Quando a API não devolve usage
     * (ex.: TTS), a entrada é gravada sem tokens e sem custo, mas conta volume.
     */
    private void recordUsage(String model, String feature, Map<?, ?> response, String refId) {
        try {
            UUID companyId = TenantContext.getCompanyId();
            if (companyId == null) {
                log.debug("Uso de mídia sem tenant no contexto; não registrado (feature={}).", feature);
                return;
            }
            OpenAiUsage.TokenUsage usage = OpenAiUsage.from(response);
            usageRecorder.record(companyId, null, AiUsageSource.MEDIA, feature, model,
                    usage != null ? usage.inputTokens() : null,
                    usage != null ? usage.outputTokens() : null,
                    refId);
        } catch (RuntimeException e) {
            log.warn("Falha ao registrar uso de mídia (feature={}, model={}): {}",
                    feature, model, e.getClass().getSimpleName());
        }
    }

    private void guard(String feature) {
        budgetGuard.assertCanSpend(TenantContext.getCompanyId(), AiUsageSource.MEDIA, feature);
    }

    private static <T> T call(java.util.function.Supplier<T> request) {
        try {
            return request.get();
        } catch (AiProviderException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new AiProviderException("Falha de mídia OpenAI: " + e.getClass().getSimpleName(), true);
        }
    }

    private static String firstChoiceContent(Map<?, ?> response) {
        if (response != null && response.get("choices") instanceof List<?> choices && !choices.isEmpty()
                && choices.get(0) instanceof Map<?, ?> choice
                && choice.get("message") instanceof Map<?, ?> message && message.get("content") != null) {
            return String.valueOf(message.get("content")).trim();
        }
        return "";
    }

    static String audioExtension(String mimeType) {
        if (mimeType == null) {
            return "ogg";
        }
        String m = mimeType.toLowerCase(java.util.Locale.ROOT);
        if (m.contains("mpeg") || m.contains("mp3")) return "mp3";
        if (m.contains("mp4") || m.contains("m4a") || m.contains("aac")) return "m4a";
        if (m.contains("wav")) return "wav";
        if (m.contains("webm")) return "webm";
        return "ogg";
    }
}
