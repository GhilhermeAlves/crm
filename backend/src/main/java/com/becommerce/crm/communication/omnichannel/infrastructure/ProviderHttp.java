package com.becommerce.crm.communication.omnichannel.infrastructure;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/** Limite de espera nas chamadas aos provedores: sem ele, um provedor travado prende o consumidor da fila. */
public final class ProviderHttp {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    /** Acima dos 7 s de "digitando…" da Evolution e bem abaixo do prazo da recuperação (5 min). */
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(60);

    private ProviderHttp() {
    }

    public static RestClient.Builder withTimeouts(RestClient.Builder builder) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT);
        factory.setReadTimeout(READ_TIMEOUT);
        return builder.requestFactory(factory);
    }
}
