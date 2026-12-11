package com.becommerce.crm.shared.websocket;

import com.becommerce.crm.shared.security.config.CurrentUserResolver;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import com.becommerce.crm.shared.websocket.config.WebSocketConfig;
import com.becommerce.crm.shared.websocket.security.RealtimeTickets;
import com.becommerce.crm.shared.websocket.security.RealtimeTopics;
import com.becommerce.crm.shared.websocket.security.StompAuthChannelInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.DispatcherServletAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.ServletWebServerFactoryAutoConfiguration;
import org.springframework.boot.autoconfigure.websocket.servlet.WebSocketServletAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Conexão de verdade, sem banco: quem entra, o que pode assinar e o que recebe. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        classes = {WebSocketConfig.class, StompAuthChannelInterceptor.class, RealtimeTickets.class},
        properties = {"server.servlet.context-path=", "app.cors.allowed-origins=https://crm.test"})
@ImportAutoConfiguration({ServletWebServerFactoryAutoConfiguration.class, DispatcherServletAutoConfiguration.class,
        WebSocketServletAutoConfiguration.class, JacksonAutoConfiguration.class})
class RealtimeConnectionTest {

    @LocalServerPort private int port;
    @Autowired private RealtimeTickets tickets;
    @Autowired private SimpMessagingTemplate messaging;
    @MockitoBean private JwtDecoder jwtDecoder;
    @MockitoBean private CurrentUserResolver resolver;

    private final UUID company = UUID.randomUUID();

    private CurrentUser user(String... permissions) {
        return new CurrentUser(UUID.randomUUID(), "a@b.c", company, company, List.of("AGENT"), List.of(permissions),
                "sub", null, "keycloak", "Ana", "AGENT");
    }

    private StompSession connect(String ticket, String origin) throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new MappingJackson2MessageConverter());
        WebSocketHttpHeaders handshake = new WebSocketHttpHeaders();
        if (origin != null) {
            handshake.setOrigin(origin);
        }
        StompHeaders headers = new StompHeaders();
        if (ticket != null) {
            headers.set("ticket", ticket);
        }
        return client.connectAsync("ws://localhost:" + port + "/api/v1/ws", handshake, headers,
                new StompSessionHandlerAdapter() { }).get(5, TimeUnit.SECONDS);
    }

    private static BlockingQueue<Map<?, ?>> subscribe(StompSession session, String destination) {
        BlockingQueue<Map<?, ?>> received = new LinkedBlockingQueue<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return Map.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                received.add((Map<?, ?>) payload);
            }
        });
        return received;
    }

    private static boolean closes(StompSession session) throws InterruptedException {
        for (int i = 0; i < 50 && session.isConnected(); i++) {
            Thread.sleep(100);
        }
        return !session.isConnected();
    }

    @Test
    void comBilhete_recebeOsAvisosDaPropriaEmpresa() throws Exception {
        StompSession session = connect(tickets.issue(user("omnichannel:read")), "https://crm.test");
        BlockingQueue<Map<?, ?>> received = subscribe(session, RealtimeTopics.inbox(company));

        Map<?, ?> payload = null;
        // A inscrição é assíncrona: repete o aviso até ela valer.
        for (int i = 0; i < 25 && payload == null; i++) {
            messaging.convertAndSend(RealtimeTopics.inbox(company), Map.of("type", "message.new"));
            payload = received.poll(200, TimeUnit.MILLISECONDS);
        }
        assertEquals(Map.of("type", "message.new"), payload);

        received.clear();
        messaging.convertAndSend(RealtimeTopics.inbox(UUID.randomUUID()), Map.of("type", "outra"));
        while ((payload = received.poll(300, TimeUnit.MILLISECONDS)) != null) {
            assertEquals("message.new", payload.get("type"));
        }
        assertNull(payload);
        session.disconnect();
    }

    @Test
    void bilheteValeUmaVez_eSemEleNaoConecta() throws Exception {
        String ticket = tickets.issue(user("omnichannel:read"));
        assertTrue(connect(ticket, null).isConnected());

        assertThrows(ExecutionException.class, () -> connect(ticket, null));
        assertThrows(ExecutionException.class, () -> connect(null, null));
    }

    @Test
    void outraOrigem_eRecusada() {
        String ticket = tickets.issue(user("omnichannel:read"));
        assertThrows(ExecutionException.class, () -> connect(ticket, "https://invasor.test"));
    }

    @Test
    void outraEmpresaCuringaOuSemPermissao_encerraAConexao() throws Exception {
        for (String destination : List.of(RealtimeTopics.inbox(UUID.randomUUID()), "/topic/**",
                "/topic/companies/*/inbox", "/queue/notifications-user1")) {
            StompSession session = connect(tickets.issue(user("omnichannel:read")), null);
            subscribe(session, destination);
            assertTrue(closes(session), destination);
        }
        StompSession session = connect(tickets.issue(user("contact:read")), null);
        subscribe(session, RealtimeTopics.inbox(company));
        assertTrue(closes(session));
    }

    @Test
    void clienteNaoPublica() throws Exception {
        StompSession listener = connect(tickets.issue(user("omnichannel:read")), null);
        BlockingQueue<Map<?, ?>> received = subscribe(listener, RealtimeTopics.inbox(company));
        StompSession sender = connect(tickets.issue(user("omnichannel:read")), null);
        sender.send(RealtimeTopics.inbox(company), Map.of("type", "falso"));

        assertTrue(closes(sender));
        assertNull(received.poll(500, TimeUnit.MILLISECONDS));
        assertFalse(sender.isConnected());
        listener.disconnect();
    }

    @Test
    void chatInterno_soAPropriaPessoaAssina() throws Exception {
        CurrentUser ana = user("team-chat:use");
        StompSession own = connect(tickets.issue(ana), null);
        subscribe(own, RealtimeTopics.teamChat(company, ana.userId()));
        StompSession other = connect(tickets.issue(ana), null);
        subscribe(other, RealtimeTopics.teamChat(company, UUID.randomUUID()));
        assertTrue(closes(other));
        StompSession inbox = connect(tickets.issue(ana), null);
        subscribe(inbox, RealtimeTopics.inbox(company));
        assertTrue(closes(inbox));
        assertTrue(own.isConnected());
        own.disconnect();
    }
}
