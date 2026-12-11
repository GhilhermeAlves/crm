package com.becommerce.crm.shared.websocket.security;

import com.becommerce.crm.shared.security.filter.CurrentUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bilhete para abrir o WebSocket. O navegador não tem o token de acesso (ele fica no
 * servidor), então pede um bilhete pela API e o apresenta no CONNECT. Vale por
 * {@link #TTL} e uma única vez.
 *
 * <p>Fica em memória, como o broker simples: os dois pressupõem uma única instância.
 */
@Component
public class RealtimeTickets {

    static final Duration TTL = Duration.ofSeconds(30);

    private record Entry(CurrentUser user, Instant expiresAt) {
    }

    private final Map<String, Entry> tickets = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final Clock clock;

    @Autowired
    public RealtimeTickets() {
        this(Clock.systemUTC());
    }

    RealtimeTickets(Clock clock) {
        this.clock = clock;
    }

    public String issue(CurrentUser user) {
        Instant now = clock.instant();
        tickets.values().removeIf(e -> !e.expiresAt().isAfter(now));
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String ticket = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tickets.put(ticket, new Entry(user, now.plus(TTL)));
        return ticket;
    }

    public Optional<CurrentUser> redeem(String ticket) {
        Entry entry = tickets.remove(ticket);
        return entry != null && entry.expiresAt().isAfter(clock.instant())
                ? Optional.of(entry.user()) : Optional.empty();
    }
}
