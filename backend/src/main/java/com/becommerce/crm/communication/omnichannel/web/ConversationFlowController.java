package com.becommerce.crm.communication.omnichannel.web;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowRunResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.StartFlowRequest;
import com.becommerce.crm.communication.omnichannel.application.service.ConversationFlowService;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Fluxos de conversa: cadastro (quem configura o atendimento) e execução na conversa (quem envia). */
@RestController
public class ConversationFlowController {

    private static final String FLOWS = "/api/v1/omnichannel/flows";
    private static final String RUN = "/api/v1/omnichannel/inbox/{conversationId}/flow";

    private final ConversationFlowService service;

    public ConversationFlowController(ConversationFlowService service) {
        this.service = service;
    }

    @GetMapping(FLOWS)
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public List<FlowResponse> list(@AuthenticationPrincipal CurrentUser principal) {
        return service.list(principal.companyId());
    }

    @PostMapping(FLOWS)
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<FlowResponse> create(@Valid @RequestBody FlowRequest request,
                                               @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(principal.companyId(), request));
    }

    @PutMapping(FLOWS + "/{id}")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public FlowResponse update(@PathVariable UUID id, @Valid @RequestBody FlowRequest request,
                               @AuthenticationPrincipal CurrentUser principal) {
        return service.update(principal.companyId(), id, request);
    }

    @DeleteMapping(FLOWS + "/{id}")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser principal) {
        service.delete(principal.companyId(), id);
        return ResponseEntity.noContent().build();
    }

    /** Fluxo em andamento na conversa (204 se não houver). */
    @GetMapping(RUN)
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<FlowRunResponse> current(@PathVariable UUID conversationId,
                                                   @AuthenticationPrincipal CurrentUser principal) {
        return service.current(principal.companyId(), conversationId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping(RUN)
    @PreAuthorize("hasAuthority('omnichannel:send')")
    public ResponseEntity<FlowRunResponse> start(@PathVariable UUID conversationId,
                                                 @Valid @RequestBody StartFlowRequest request,
                                                 @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.start(principal.companyId(), conversationId,
                request.flowId(), actor(principal)));
    }

    @DeleteMapping(RUN)
    @PreAuthorize("hasAuthority('omnichannel:send')")
    public ResponseEntity<Void> stop(@PathVariable UUID conversationId,
                                     @AuthenticationPrincipal CurrentUser principal) {
        service.stop(principal.companyId(), conversationId, actor(principal));
        return ResponseEntity.noContent().build();
    }

    private static Actor actor(CurrentUser principal) {
        return new Actor(principal.userId(), principal.displayName());
    }
}
