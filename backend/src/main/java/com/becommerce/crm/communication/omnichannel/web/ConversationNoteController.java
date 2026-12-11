package com.becommerce.crm.communication.omnichannel.web;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationNoteResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.NoteRequest;
import com.becommerce.crm.communication.omnichannel.application.service.ConversationNoteService;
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

/** Anotações da equipe. Escreve quem atende ou gerencia; apaga o autor ou quem gerencia. */
@RestController
@RequestMapping("/api/v1/omnichannel/inbox/{conversationId}/notes")
public class ConversationNoteController {

    private final ConversationNoteService service;

    public ConversationNoteController(ConversationNoteService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<List<ConversationNoteResponse>> list(@PathVariable UUID conversationId,
                                                               @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(service.list(principal.companyId(), conversationId, actor(principal),
                OmnichannelInboxController.canSeeAll(principal)));
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('omnichannel:send', 'omnichannel:update')")
    public ResponseEntity<ConversationNoteResponse> add(@PathVariable UUID conversationId,
                                                        @Valid @RequestBody NoteRequest request,
                                                        @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.add(principal.companyId(), conversationId, request.body(), actor(principal)));
    }

    @DeleteMapping("/{noteId}")
    @PreAuthorize("hasAnyAuthority('omnichannel:send', 'omnichannel:update')")
    public ResponseEntity<Void> delete(@PathVariable UUID conversationId, @PathVariable UUID noteId,
                                       @AuthenticationPrincipal CurrentUser principal) {
        service.delete(principal.companyId(), conversationId, noteId, actor(principal),
                OmnichannelInboxController.canSeeAll(principal));
        return ResponseEntity.noContent().build();
    }

    private static Actor actor(CurrentUser principal) {
        return new Actor(principal.userId(), principal.displayName());
    }
}
