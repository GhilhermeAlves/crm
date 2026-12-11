package com.becommerce.crm.shared.websocket.security;

import com.becommerce.crm.shared.security.config.CurrentUserResolver;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Autentica e autoriza os frames STOMP recebidos.
 *
 * <ul>
 *   <li>CONNECT: exige o bilhete de {@link RealtimeTickets} (cabeçalho {@code ticket},
 *       usado pelo navegador) ou o JWT em {@code Authorization: Bearer}, resolvido com o
 *       mesmo {@link CurrentUserResolver} dos endpoints REST;</li>
 *   <li>SUBSCRIBE: só nos destinos permitidos por {@link RealtimeTopics};</li>
 *   <li>SEND e demais: recusados. O cliente só escuta; sem isso, ele poderia publicar
 *       direto num tópico do broker.</li>
 * </ul>
 *
 * <p>A recusa lança {@link IllegalArgumentException}, que encerra a sessão.
 */
@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtDecoder jwtDecoder;
    private final CurrentUserResolver currentUserResolver;
    private final RealtimeTickets tickets;

    public StompAuthChannelInterceptor(JwtDecoder jwtDecoder, CurrentUserResolver currentUserResolver,
                                       RealtimeTickets tickets) {
        this.jwtDecoder = jwtDecoder;
        this.currentUserResolver = currentUserResolver;
        this.tickets = tickets;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        StompCommand command = accessor == null ? null : accessor.getCommand();
        if (command == null) {
            // Sinal de vida (heartbeat) ou mensagem interna.
            return message;
        }
        switch (command) {
            case CONNECT, STOMP -> accessor.setUser(authenticate(accessor));
            case SUBSCRIBE -> authorize(accessor);
            case UNSUBSCRIBE, DISCONNECT -> {
            }
            default -> throw new IllegalArgumentException("Comando STOMP não permitido: " + command);
        }
        return message;
    }

    private Authentication authenticate(StompHeaderAccessor accessor) {
        String ticket = accessor.getFirstNativeHeader("ticket");
        if (ticket != null) {
            CurrentUser user = tickets.redeem(ticket).orElseThrow(
                    () -> new IllegalArgumentException("Bilhete de conexão inválido ou expirado."));
            return authentication(user, null);
        }
        String authorization = accessor.getFirstNativeHeader("Authorization");
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            throw new IllegalArgumentException("Conexão STOMP sem autenticação.");
        }
        try {
            Jwt jwt = jwtDecoder.decode(authorization.substring(BEARER_PREFIX.length()).trim());
            return authentication(currentUserResolver.resolve(jwt), jwt);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Autenticação STOMP inválida: " + e.getMessage());
        }
    }

    private static Authentication authentication(CurrentUser user, Jwt jwt) {
        List<SimpleGrantedAuthority> authorities = user.permissions().stream()
                .map(SimpleGrantedAuthority::new).toList();
        return new UsernamePasswordAuthenticationToken(user, jwt, authorities);
    }

    private static void authorize(StompHeaderAccessor accessor) {
        if (!(accessor.getUser() instanceof Authentication auth
                && auth.getPrincipal() instanceof CurrentUser user
                && RealtimeTopics.canSubscribe(user, accessor.getDestination()))) {
            throw new IllegalArgumentException("Inscrição não permitida.");
        }
    }
}
