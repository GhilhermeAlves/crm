package com.becommerce.crm.integration.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Chamadas HTTP para sistemas das empresas, com proteção contra SSRF: só http/https,
 * sem seguir redirecionamentos, e nunca para endereços internos (loopback, rede
 * privada, link-local, metadados de nuvem). Tempo limite curto e resposta limitada.
 */
@Component
public class SafeHttpExecutor {

    /** Resposta resumida: corpo como mapa (JSON) ou {"texto": ...}. */
    public record Result(int status, Map<String, Object> body, long durationMs) {
        public boolean success() {
            return status >= 200 && status < 300;
        }
    }

    public static class BlockedTargetException extends RuntimeException {
        public BlockedTargetException(String message) {
            super(message);
        }
    }

    static final int MAX_RESPONSE_BYTES = 256 * 1024;
    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpClient client;
    private final Duration timeout;
    private final boolean allowPrivate;

    public SafeHttpExecutor(@Value("${integrations.http.timeout-seconds:10}") int timeoutSeconds,
                            @Value("${integrations.http.allow-private-networks:false}") boolean allowPrivate) {
        this.timeout = Duration.ofSeconds(Math.max(1, Math.min(timeoutSeconds, 30)));
        this.allowPrivate = allowPrivate;
        this.client = HttpClient.newBuilder()
                .connectTimeout(this.timeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public Result execute(String method, String url, Map<String, String> headers, String body) {
        URI uri = validate(url);
        HttpRequest.Builder request = HttpRequest.newBuilder(uri).timeout(timeout);
        headers.forEach((k, v) -> {
            if (k != null && !k.isBlank() && v != null && !RESTRICTED.contains(k.toLowerCase(Locale.ROOT))) {
                request.header(k.strip(), v);
            }
        });
        boolean noBody = "GET".equals(method) || body == null || body.isEmpty();
        request.method(method, noBody ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        long start = System.nanoTime();
        try {
            HttpResponse<InputStream> response = client.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
            byte[] bytes;
            try (InputStream in = response.body()) {
                bytes = in.readNBytes(MAX_RESPONSE_BYTES);
            }
            long ms = (System.nanoTime() - start) / 1_000_000;
            return new Result(response.statusCode(), parse(bytes,
                    response.headers().firstValue("content-type").orElse("")), ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("A chamada foi interrompida.");
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível falar com " + uri.getHost() + " (tempo esgotado ou recusado).");
        }
    }

    private static final java.util.Set<String> RESTRICTED = java.util.Set.of(
            "host", "content-length", "connection", "upgrade", "expect", "transfer-encoding");

    /** Valida esquema e destino; lança {@link BlockedTargetException} com mensagem para o usuário. */
    public URI validate(String url) {
        URI uri;
        try {
            uri = URI.create(url == null ? "" : url.strip());
        } catch (IllegalArgumentException e) {
            throw new BlockedTargetException("Endereço inválido.");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("https") && !scheme.equals("http")) {
            throw new BlockedTargetException("Use um endereço http:// ou https://.");
        }
        if (uri.getHost() == null || uri.getHost().isBlank() || uri.getUserInfo() != null) {
            throw new BlockedTargetException("Endereço inválido.");
        }
        if (!allowPrivate) {
            try {
                for (InetAddress address : InetAddress.getAllByName(uri.getHost())) {
                    if (isInternal(address)) {
                        throw new BlockedTargetException("Endereços internos não são permitidos.");
                    }
                }
            } catch (UnknownHostException e) {
                throw new BlockedTargetException("Não encontramos o servidor " + uri.getHost() + ".");
            }
        }
        return uri;
    }

    static boolean isInternal(InetAddress a) {
        if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress()
                || a.isMulticastAddress()) {
            return true;
        }
        byte[] b = a.getAddress();
        if (b.length == 4) {
            int first = b[0] & 0xff;
            int second = b[1] & 0xff;
            return first == 0 || (first == 100 && second >= 64 && second <= 127) // CGNAT
                    || (first == 169 && second == 254) || (first == 198 && (second == 18 || second == 19));
        }
        if (a instanceof Inet6Address) {
            int first = b[0] & 0xff;
            return (first & 0xfe) == 0xfc; // fc00::/7 (ULA)
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parse(byte[] bytes, String contentType) {
        String text = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
        if (contentType.contains("json") || text.stripLeading().startsWith("{") || text.stripLeading().startsWith("[")) {
            try {
                Object value = JSON.readValue(text, Object.class);
                if (value instanceof Map<?, ?> map) {
                    return (Map<String, Object>) map;
                }
                Map<String, Object> wrapped = new LinkedHashMap<>();
                wrapped.put("itens", value);
                return wrapped;
            } catch (IOException ignored) {
                // não é JSON válido: cai para texto
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("texto", text.length() > 4000 ? text.substring(0, 4000) : text);
        return out;
    }
}
