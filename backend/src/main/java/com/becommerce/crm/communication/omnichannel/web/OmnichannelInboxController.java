package com.becommerce.crm.communication.omnichannel.web;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.dto.AssignRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationDetailResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationEventResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.BulkRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.BulkResult;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxFilter;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxListResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxMessageHit;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxMessageQuery;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxTab;
import com.becommerce.crm.communication.omnichannel.application.dto.MessageResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.MoveQueueRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.ResolveRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.SnoozeRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.TicketResponse;
import org.springframework.security.access.AccessDeniedException;
import com.becommerce.crm.communication.omnichannel.application.dto.WindowFilter;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.application.dto.SendMessageRequest;
import com.becommerce.crm.communication.omnichannel.application.port.input.OmnichannelInboxUseCase;
import com.becommerce.crm.communication.omnichannel.application.service.InboxBulkService;
import com.becommerce.crm.shared.application.dto.PageResponse;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Inbox omnichannel: conversas, mensagens e envio. Scoped à empresa ativa (RLS). */
@RestController
@RequestMapping("/api/v1/omnichannel/inbox")
public class OmnichannelInboxController {

    private final OmnichannelInboxUseCase inboxUseCase;

    private final InboxBulkService bulkService;

    public OmnichannelInboxController(OmnichannelInboxUseCase inboxUseCase, InboxBulkService bulkService) {
        this.inboxUseCase = inboxUseCase;
        this.bulkService = bulkService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<InboxListResponse> listConversations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) InboxTab tab,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID channelId,
            @RequestParam(required = false) ChannelType channelType,
            @RequestParam(required = false) UUID queueId,
            @RequestParam(defaultValue = "RECENT") String sort,
            @RequestParam(required = false) UUID assigneeId,
            @RequestParam(required = false) Boolean group,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate lastFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate lastTo,
            @RequestParam(required = false) WindowFilter window,
            @RequestParam(required = false) UUID tagId,
            @AuthenticationPrincipal CurrentUser principal) {
        if (tab == InboxTab.ALL && !canSeeAll(principal)) {
            throw new AccessDeniedException("A aba Todas é só para quem gerencia o Inbox.");
        }
        InboxFilter filter = new InboxFilter(tab, q, channelId, channelType, queueId,
                "OLDEST".equalsIgnoreCase(sort), assigneeId, group, unreadOnly, lastFrom, lastTo, window,
                tagId);
        return ResponseEntity.ok(inboxUseCase.listConversations(principal.companyId(), principal.userId(),
                filter, page, Math.min(Math.max(pageSize, 1), 100)));
    }

    @GetMapping("/messages/search")
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<PageResponse<InboxMessageHit>> searchAllMessages(
            @RequestParam String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) ChannelType channelType,
            @RequestParam(required = false) UUID queueId,
            @RequestParam(required = false) UUID assigneeId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int pageSize,
            @AuthenticationPrincipal CurrentUser principal) {
        InboxMessageQuery query = new InboxMessageQuery(q, from, to, channelType, queueId, assigneeId,
                canSeeAll(principal));
        return ResponseEntity.ok(inboxUseCase.searchAllMessages(principal.companyId(), principal.userId(), query,
                Math.max(page, 0), Math.min(Math.max(pageSize, 1), 100)));
    }

    /** A permissão depende da ação: a mesma exigida quando ela é feita em uma conversa só. */
    @PostMapping("/bulk")
    @PreAuthorize("hasAnyAuthority('omnichannel:update', 'omnichannel:send', 'omnichannel:takeover')")
    public ResponseEntity<BulkResult> bulk(@Valid @RequestBody BulkRequest request,
                                           @AuthenticationPrincipal CurrentUser principal) {
        boolean manager = canSeeAll(principal);
        boolean allowed = manager || switch (request.action()) {
            case ASSIGN, UNASSIGN, PENDING -> principal.permissions().contains("omnichannel:takeover");
            case SECTOR, READ, UNREAD -> principal.permissions().contains("omnichannel:send");
            case RESOLVE -> false;
        };
        if (!allowed) {
            throw new AccessDeniedException("Você não tem permissão para esta ação.");
        }
        return ResponseEntity.ok(bulkService.run(principal.companyId(), request, actor(principal)));
    }

    @GetMapping("/{conversationId}")
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<ConversationDetailResponse> getConversation(
            @PathVariable UUID conversationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int pageSize,
            @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.getConversation(principal.companyId(), conversationId, page, pageSize));
    }

    @GetMapping("/{conversationId}/messages/search")
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<java.util.List<com.becommerce.crm.communication.omnichannel.application.dto.MessageSearchResult>>
            searchMessages(@PathVariable UUID conversationId,
                           @RequestParam String q,
                           @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.searchMessages(principal.companyId(), conversationId, q));
    }

    @PostMapping("/{conversationId}/messages")
    @PreAuthorize("hasAuthority('omnichannel:send')")
    public ResponseEntity<MessageResponse> send(@PathVariable UUID conversationId,
                                                @Valid @RequestBody SendMessageRequest request,
                                                @AuthenticationPrincipal CurrentUser principal) {
        MessageResponse response = inboxUseCase.send(principal.companyId(), conversationId, request.body(),
                principal.displayName());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{conversationId}/messages/{messageId}/retry")
    @PreAuthorize("hasAuthority('omnichannel:send')")
    public ResponseEntity<MessageResponse> retry(@PathVariable UUID conversationId,
                                                 @PathVariable UUID messageId,
                                                 @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.retry(principal.companyId(), conversationId, messageId));
    }

    @PostMapping("/{conversationId}/read")
    @PreAuthorize("hasAnyAuthority('omnichannel:update', 'omnichannel:send')")
    public ResponseEntity<Void> markRead(@PathVariable UUID conversationId,
                                         @AuthenticationPrincipal CurrentUser principal) {
        inboxUseCase.markRead(principal.companyId(), conversationId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{conversationId}/takeover")
    @PreAuthorize("hasAuthority('omnichannel:takeover')")
    public ResponseEntity<ConversationResponse> takeover(@PathVariable UUID conversationId,
                                                         @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.takeover(principal.companyId(), conversationId, actor(principal)));
    }

    @PostMapping("/{conversationId}/release")
    @PreAuthorize("hasAuthority('omnichannel:takeover')")
    public ResponseEntity<ConversationResponse> release(@PathVariable UUID conversationId,
                                                        @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.release(principal.companyId(), conversationId, actor(principal)));
    }

    @PostMapping("/{conversationId}/accept")
    @PreAuthorize("hasAnyAuthority('omnichannel:takeover', 'omnichannel:send')")
    public ResponseEntity<ConversationResponse> accept(@PathVariable UUID conversationId,
                                                       @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.accept(principal.companyId(), conversationId, actor(principal)));
    }

    @PostMapping("/{conversationId}/resolve")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<ConversationResponse> resolve(@PathVariable UUID conversationId,
                                                        @Valid @RequestBody(required = false) ResolveRequest request,
                                                        @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.resolve(principal.companyId(), conversationId, request,
                actor(principal)));
    }

    @PostMapping("/{conversationId}/queue")
    @PreAuthorize("hasAnyAuthority('omnichannel:update', 'omnichannel:send')")
    public ResponseEntity<ConversationResponse> moveToQueue(@PathVariable UUID conversationId,
                                                            @RequestBody MoveQueueRequest request,
                                                            @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.moveToQueue(principal.companyId(), conversationId, request.queueId(),
                actor(principal)));
    }

    @GetMapping("/agents")
    @PreAuthorize("hasAnyAuthority('omnichannel:takeover', 'omnichannel:update')")
    public ResponseEntity<List<AgentOption>> listAgents(@AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.listAgents(principal.companyId()));
    }

    @PostMapping("/{conversationId}/assign")
    @PreAuthorize("hasAnyAuthority('omnichannel:takeover', 'omnichannel:update')")
    public ResponseEntity<ConversationResponse> assign(@PathVariable UUID conversationId,
                                                       @Valid @RequestBody AssignRequest request,
                                                       @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.assign(principal.companyId(), conversationId, request.userId(),
                actor(principal)));
    }

    @PostMapping("/{conversationId}/unassign")
    @PreAuthorize("hasAnyAuthority('omnichannel:takeover', 'omnichannel:update')")
    public ResponseEntity<ConversationResponse> unassign(@PathVariable UUID conversationId,
                                                         @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.unassign(principal.companyId(), conversationId, actor(principal)));
    }

    @PostMapping("/{conversationId}/pending")
    @PreAuthorize("hasAnyAuthority('omnichannel:takeover', 'omnichannel:update')")
    public ResponseEntity<ConversationResponse> setPending(@PathVariable UUID conversationId,
                                                           @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.setPending(principal.companyId(), conversationId, actor(principal)));
    }

    @PostMapping("/{conversationId}/unread")
    @PreAuthorize("hasAnyAuthority('omnichannel:update', 'omnichannel:send')")
    public ResponseEntity<ConversationResponse> markUnread(@PathVariable UUID conversationId,
                                                           @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.markUnread(principal.companyId(), conversationId, actor(principal)));
    }

    @PostMapping("/{conversationId}/restart-ai")
    @PreAuthorize("hasAuthority('omnichannel:takeover')")
    public ResponseEntity<ConversationResponse> restartAi(@PathVariable UUID conversationId,
                                                          @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.restartAi(principal.companyId(), conversationId, actor(principal)));
    }

    @PutMapping("/{conversationId}/pin")
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<Void> pin(@PathVariable UUID conversationId,
                                    @AuthenticationPrincipal CurrentUser principal) {
        inboxUseCase.setPinned(principal.companyId(), conversationId, principal.userId(), true);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{conversationId}/pin")
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<Void> unpin(@PathVariable UUID conversationId,
                                      @AuthenticationPrincipal CurrentUser principal) {
        inboxUseCase.setPinned(principal.companyId(), conversationId, principal.userId(), false);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{conversationId}/events")
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<List<ConversationEventResponse>> listEvents(
            @PathVariable UUID conversationId, @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.listEvents(principal.companyId(), conversationId));
    }

    @GetMapping("/{conversationId}/tickets")
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<List<TicketResponse>> listTickets(
            @PathVariable UUID conversationId, @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.listTickets(principal.companyId(), conversationId));
    }

    private static Actor actor(CurrentUser principal) {
        return new Actor(principal.userId(), principal.displayName());
    }

    /** "Todos": quem gerencia o Inbox (omnichannel:update) e os admins (CRM_ADMIN/SUPER_ADMIN). */
    static boolean canSeeAll(CurrentUser principal) {
        return principal.permissions().contains("omnichannel:update")
                || principal.roles().contains("CRM_ADMIN")
                || principal.roles().contains("SUPER_ADMIN");
    }

    @PostMapping("/{conversationId}/snooze")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<ConversationResponse> snooze(@PathVariable UUID conversationId,
                                                       @Valid @RequestBody SnoozeRequest request,
                                                       @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(inboxUseCase.snooze(principal.companyId(), conversationId, request.until(),
                actor(principal)));
    }
}
