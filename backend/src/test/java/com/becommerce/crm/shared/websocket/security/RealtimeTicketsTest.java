package com.becommerce.crm.shared.websocket.security;

import com.becommerce.crm.shared.security.filter.CurrentUser;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RealtimeTicketsTest {

    @Test
    void bilheteVence() {
        Clock clock = mock(Clock.class);
        Instant now = Instant.now(Clock.system(ZoneOffset.UTC));
        when(clock.instant()).thenReturn(now);
        RealtimeTickets tickets = new RealtimeTickets(clock);
        CurrentUser user = new CurrentUser(UUID.randomUUID(), "a@b.c", UUID.randomUUID(), null, List.of(), List.of(),
                "sub", null, null, "Ana", null);
        String valid = tickets.issue(user);
        String late = tickets.issue(user);

        when(clock.instant()).thenReturn(now.plus(RealtimeTickets.TTL).minusMillis(1));
        assertTrue(tickets.redeem(valid).isPresent());
        when(clock.instant()).thenReturn(now.plus(RealtimeTickets.TTL));
        assertTrue(tickets.redeem(late).isEmpty());
    }
}
