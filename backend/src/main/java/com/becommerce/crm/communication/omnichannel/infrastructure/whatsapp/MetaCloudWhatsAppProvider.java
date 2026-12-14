package com.becommerce.crm.communication.omnichannel.infrastructure.whatsapp;

import com.becommerce.crm.communication.omnichannel.infrastructure.ChannelCredentialResolver;
import com.becommerce.crm.communication.omnichannel.application.port.output.TemplateCatalog;
import com.becommerce.crm.communication.omnichannel.infrastructure.ProviderHttp;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Adapter WhatsApp Cloud API (Meta) atrás de {@link WhatsAppProvider}. Sempre
 * registrado; usado pelos canais com provider {@code META_CLOUD} via
 * {@link RoutingWhatsAppProvider}.
 *
 * <p>Contrato (Graph API):
 * <ul>
 *   <li>POST {@code /{version}/{phone-number-id}/messages} com
 *       {@code {"messaging_product":"whatsapp","to":"…","type":"text","text":{…}}}</li>
 *   <li>Header {@code Authorization: Bearer <token>}</li>
 *   <li>Resposta contém {@code messages[0].id} (wamid)</li>
 * </ul>
 *
 * <p>O {@code phone_number_id} é o {@code externalId} do canal. O token vem do env
 * apontado pelo {@code secretsRef} do canal, com fallback para
 * {@code META_WHATSAPP_ACCESS_TOKEN}. Nunca loga nem persiste o token.
 * Arquivos: o envio sobe o arquivo em {@code /{phone-number-id}/media} e manda o id; o
 * recebimento troca o id por um endereço temporário. Voz ainda não é suportada.
 */
@Component
public class MetaCloudWhatsAppProvider implements WhatsAppProvider, TemplateCatalog {

    private static final int TEMPLATE_PAGE_SIZE = 100;
    private static final int TEMPLATE_MAX_PAGES = 10;

    static final String DEFAULT_TOKEN_ENV = "META_WHATSAPP_ACCESS_TOKEN";

    private final RestClient restClient;
    private final String baseUrl;
    private final String apiVersion;
    private final ChannelCredentialResolver credentials;

    @Autowired
    public MetaCloudWhatsAppProvider(
            @Value("${omnichannel.whatsapp.meta.base-url:https://graph.facebook.com}") String baseUrl,
            @Value("${omnichannel.whatsapp.meta.api-version:v25.0}") String apiVersion,
            RestClient.Builder restClientBuilder, ChannelCredentialResolver credentials) {
        this(credentials, baseUrl, apiVersion, ProviderHttp.withTimeouts(restClientBuilder));
    }

    /** Testes: token só por variáveis de ambiente simuladas. */
    MetaCloudWhatsAppProvider(String baseUrl, String apiVersion, RestClient.Builder restClientBuilder,
                              Function<String, String> env) {
        this(new ChannelCredentialResolver(null, env), baseUrl, apiVersion, restClientBuilder);
    }

    private MetaCloudWhatsAppProvider(ChannelCredentialResolver credentials, String baseUrl, String apiVersion, RestClient.Builder restClientBuilder) {
        this.baseUrl = baseUrl == null ? "" : baseUrl.replaceAll("/+$", "");
        this.apiVersion = apiVersion;
        this.restClient = restClientBuilder.build();
        this.credentials = credentials;
    }

    @Override
    public SendResult send(SendRequest request) {
        return sendMessage(request, "text", Map.of("preview_url", false, "body", request.body()));
    }

    @Override
    public SendResult sendMedia(SendRequest request, OutboundMedia media) {
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("id", upload(request, media));
        if (media.caption() != null && !"audio".equals(media.kind())) {
            content.put("caption", media.caption());
        }
        if ("document".equals(media.kind())) {
            content.put("filename", media.fileName());
        }
        return sendMessage(request, media.kind(), content);
    }

    /** {@code mediaId} vem no webhook. O endereço do arquivo vale por poucos minutos e também exige o token. */
    @Override
    public Optional<MediaContent> downloadMedia(String phoneNumberId, String mediaId, String secretsRef) {
        String token = resolveToken(secretsRef);
        Map<?, ?> info = call(() -> restClient.get()
                .uri(baseUrl + "/{version}/{mediaId}", apiVersion, mediaId)
                .header("Authorization", "Bearer " + token)
                .retrieve()
                .onStatus(HttpStatusCode::isError, MetaCloudWhatsAppProvider::fail)
                .body(Map.class));
        if (info == null || info.get("url") == null) {
            return Optional.empty();
        }
        byte[] data = call(() -> restClient.get()
                .uri(URI.create(String.valueOf(info.get("url"))))
                .header("Authorization", "Bearer " + token)
                .retrieve()
                .onStatus(HttpStatusCode::isError, MetaCloudWhatsAppProvider::fail)
                .body(byte[].class));
        Object mime = info.get("mime_type");
        return data == null ? Optional.empty()
                : Optional.of(new MediaContent(data, mime == null ? null : String.valueOf(mime), null));
    }

    @Override
    public SendResult sendTemplate(SendRequest request, TemplateMessage template) {
        List<Map<String, Object>> parameters = new ArrayList<>();
        for (TemplateParameter p : template.parameters()) {
            Map<String, Object> parameter = new LinkedHashMap<>();
            parameter.put("type", "text");
            if (p.name() != null) {
                parameter.put("parameter_name", p.name());
            }
            parameter.put("text", p.value());
            parameters.add(parameter);
        }
        return sendMessage(request, "template", Map.of(
                "name", template.name(),
                "language", Map.of("code", template.language()),
                "components", parameters.isEmpty() ? List.of()
                        : List.of(Map.of("type", "body", "parameters", parameters))));
    }

    /** {@code accountId} é a conta do WhatsApp (WABA), dona dos modelos. */
    @Override
    public List<RemoteTemplate> list(String accountId, String secretsRef) {
        String token = resolveToken(secretsRef);
        List<RemoteTemplate> templates = new ArrayList<>();
        URI next = UriComponentsBuilder.fromUriString(baseUrl)
                .pathSegment(apiVersion, accountId, "message_templates")
                .queryParam("fields", "name,language,status,category,components").queryParam("limit", TEMPLATE_PAGE_SIZE)
                .build().encode().toUri();
        for (int page = 0; next != null && page < TEMPLATE_MAX_PAGES; page++) {
            URI uri = next;
            Map<?, ?> response = call(() -> restClient.get().uri(uri)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, MetaCloudWhatsAppProvider::fail)
                    .body(Map.class));
            templates.addAll(MetaTemplateParser.parse(response));
            next = MetaTemplateParser.nextPage(response);
        }
        return templates;
    }

    private String upload(SendRequest request, OutboundMedia media) {
        String phoneNumberId = requirePhoneNumberId(request);
        String token = resolveToken(request.secretsRef());
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.parseMediaType(media.mimeType()));
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("messaging_product", "whatsapp");
        form.add("type", media.mimeType());
        form.add("file", new HttpEntity<>(new ByteArrayResource(media.data()) {
            @Override
            public String getFilename() {
                return media.fileName();
            }
        }, fileHeaders));
        Map<?, ?> response = call(() -> restClient.post()
                .uri(baseUrl + "/{version}/{phoneNumberId}/media", apiVersion, phoneNumberId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(form)
                .retrieve()
                .onStatus(HttpStatusCode::isError, MetaCloudWhatsAppProvider::fail)
                .body(Map.class));
        if (response == null || response.get("id") == null) {
            throw new OmnichannelProviderException("Meta não devolveu o id do arquivo");
        }
        return String.valueOf(response.get("id"));
    }

    private SendResult sendMessage(SendRequest request, String type, Map<String, Object> content) {
        String phoneNumberId = requirePhoneNumberId(request);
        String token = resolveToken(request.secretsRef());
        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "recipient_type", "individual",
                "to", request.to(),
                "type", type,
                type, content);
        Map<?, ?> response = call(() -> restClient.post()
                .uri(baseUrl + "/{version}/{phoneNumberId}/messages", apiVersion, phoneNumberId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, MetaCloudWhatsAppProvider::fail)
                .body(Map.class));
        String externalId = extractMessageId(response);
        if (externalId == null || externalId.isBlank()) {
            throw new OmnichannelProviderException("Meta resposta sem id de mensagem");
        }
        return new SendResult(externalId);
    }

    private static void fail(HttpRequest request, ClientHttpResponse response) throws IOException {
        throw new OmnichannelProviderException("Meta HTTP " + response.getStatusCode().value());
    }

    private static <T> T call(Supplier<T> action) {
        try {
            return action.get();
        } catch (OmnichannelProviderException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new OmnichannelProviderException("Falha Meta: " + e.getMessage(), e);
        }
    }

    private static String requirePhoneNumberId(SendRequest request) {
        String phoneNumberId = request.phoneNumberId();
        if (phoneNumberId == null || phoneNumberId.isBlank()) {
            throw new OmnichannelProviderException("Canal sem phone_number_id da Meta (externalId)");
        }
        return phoneNumberId;
    }

    @Override
    public String providerName() {
        return "META_CLOUD";
    }

    private String resolveToken(String secretsRef) {
        return credentials.resolve(secretsRef, DEFAULT_TOKEN_ENV, "Meta");
    }

    private static String extractMessageId(Map<?, ?> response) {
        if (response != null && response.get("messages") instanceof List<?> messages && !messages.isEmpty()
                && messages.get(0) instanceof Map<?, ?> first && first.get("id") != null) {
            return String.valueOf(first.get("id"));
        }
        return null;
    }
}
