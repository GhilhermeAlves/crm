package com.becommerce.crm.communication.omnichannel.web;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.ScheduleMessageRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.ScheduledMessageResponse;
import com.becommerce.crm.communication.omnichannel.application.service.ScheduledMessageService;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Mensagens programadas da conversa. Programa e cancela quem pode enviar. */
@RestController
@RequestMapping("/api/v1/omnichannel/inbox/{conversationId}/scheduled-messages")
public class ScheduledMessageController {

    private final ScheduledMessageService service;

    public ScheduledMessageController(ScheduledMessageService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<List<ScheduledMessageResponse>> list(@PathVariable UUID conversationId,
                                                               @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(service.list(principal.companyId(), conversationId));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('omnichannel:send')")
    public ResponseEntity<ScheduledMessageResponse> create(@PathVariable UUID conversationId,
                                                           @Valid @RequestBody ScheduleMessageRequest request,
                                                           @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.create(principal.companyId(), conversationId, request, actor(principal)));
    }

    @DeleteMapping("/{scheduledId}")
    @PreAuthorize("hasAuthority('omnichannel:send')")
    public ResponseEntity<Void> cancel(@PathVariable UUID conversationId, @PathVariable UUID scheduledId,
                                       @AuthenticationPrincipal CurrentUser principal) {
        service.cancel(principal.companyId(), conversationId, scheduledId, actor(principal));
        return ResponseEntity.noContent().build();
    }

    private static Actor actor(CurrentUser principal) {
        return new Actor(principal.userId(), principal.displayName());
    }
}
