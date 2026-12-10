package com.becommerce.crm.shared.websocket.web;

import com.becommerce.crm.shared.security.filter.CurrentUser;
import com.becommerce.crm.shared.websocket.security.RealtimeTickets;
import com.becommerce.crm.shared.websocket.security.RealtimeTopics;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Entrega o bilhete que abre a conexão em tempo real. Cada tópico ainda confere a permissão. */
@RestController
@RequestMapping("/api/v1/realtime")
public class RealtimeController {

    private final RealtimeTickets tickets;

    public RealtimeController(RealtimeTickets tickets) {
        this.tickets = tickets;
    }

    public record TicketResponse(String ticket, String inboxTopic, String teamChatTopic) {
    }

    @PostMapping("/ticket")
    @PreAuthorize("hasAnyAuthority('omnichannel:read', 'team-chat:use')")
    public ResponseEntity<TicketResponse> ticket(@AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new TicketResponse(tickets.issue(principal), RealtimeTopics.inbox(principal.companyId()),
                        RealtimeTopics.teamChat(principal.companyId(), principal.userId())));
    }
}
