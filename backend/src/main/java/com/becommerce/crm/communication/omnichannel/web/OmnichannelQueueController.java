package com.becommerce.crm.communication.omnichannel.web;

import com.becommerce.crm.communication.omnichannel.application.dto.QueueRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.QueueResponse;
import com.becommerce.crm.communication.omnichannel.application.port.input.OmnichannelQueueUseCase;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Filas (setores) do Inbox. Leitura para quem vê o Inbox; cadastro para quem gerencia. */
@RestController
@RequestMapping("/api/v1/omnichannel/queues")
public class OmnichannelQueueController {

    private final OmnichannelQueueUseCase queueUseCase;

    public OmnichannelQueueController(OmnichannelQueueUseCase queueUseCase) {
        this.queueUseCase = queueUseCase;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<List<QueueResponse>> list(@AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(queueUseCase.list(principal.companyId()));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<QueueResponse> create(@Valid @RequestBody QueueRequest request,
                                                @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(queueUseCase.create(principal.companyId(), request.name()));
    }

    @PutMapping("/{queueId}")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<QueueResponse> rename(@PathVariable UUID queueId,
                                                @Valid @RequestBody QueueRequest request,
                                                @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(queueUseCase.rename(principal.companyId(), queueId, request.name()));
    }

    @DeleteMapping("/{queueId}")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<Void> delete(@PathVariable UUID queueId,
                                       @AuthenticationPrincipal CurrentUser principal) {
        queueUseCase.delete(principal.companyId(), queueId);
        return ResponseEntity.noContent().build();
    }
}
