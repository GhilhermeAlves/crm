package com.becommerce.crm.shared.websocket.config;

import com.becommerce.crm.shared.websocket.security.StompAuthChannelInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

/**
 * WebSocket/STOMP. O nginx leva {@link #ENDPOINT} direto ao backend (o relay do
 * auth-service só repassa HTTP); por isso o handshake é público e quem autentica é o
 * CONNECT, em {@link StompAuthChannelInterceptor}.
 *
 * <p>O broker é em memória: funciona com uma instância do backend. Com mais de uma,
 * é preciso um broker externo.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    public static final String ENDPOINT = "/api/v1/ws";

    private static final long HEARTBEAT_MS = 20_000;
    /** Conexão que não se identifica neste prazo é encerrada. */
    private static final int TIME_TO_CONNECT_MS = 10_000;
    /** O cliente só envia CONNECT e SUBSCRIBE. */
    private static final int MAX_MESSAGE_BYTES = 8 * 1024;

    private final StompAuthChannelInterceptor authInterceptor;
    private final TaskScheduler scheduler;
    private final String allowedOrigins;

    public WebSocketConfig(@Lazy StompAuthChannelInterceptor authInterceptor,
                           @Lazy TaskScheduler messageBrokerTaskScheduler,
                           @Value("${app.cors.allowed-origins:}") String allowedOrigins) {
        this.authInterceptor = authInterceptor;
        this.scheduler = messageBrokerTaskScheduler;
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic", "/queue")
                .setHeartbeatValue(new long[] {HEARTBEAT_MS, HEARTBEAT_MS})
                .setTaskScheduler(scheduler);
        config.setApplicationDestinationPrefixes("/app");
        config.setUserDestinationPrefix("/user");
    }

    /** Aceita a mesma origem e as de {@code app.cors.allowed-origins}. */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint(ENDPOINT)
                .setAllowedOrigins(StringUtils.tokenizeToStringArray(allowedOrigins, ","));
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        registration.setTimeToFirstMessage(TIME_TO_CONNECT_MS).setMessageSizeLimit(MAX_MESSAGE_BYTES);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }
}
