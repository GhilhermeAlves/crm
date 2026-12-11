package com.becommerce.crm.communication.omnichannel.web;

import com.becommerce.crm.communication.omnichannel.application.dto.QuickReplyRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.QuickReplyResponse;
import com.becommerce.crm.communication.omnichannel.application.service.QuickReplyService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Atalhos de mensagem. Leitura para quem vê o Inbox; cadastro para quem gerencia. */
@RestController
@RequestMapping("/api/v1/omnichannel/quick-replies")
public class QuickReplyController {

    private final QuickReplyService service;

    public QuickReplyController(QuickReplyService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<List<QuickReplyResponse>> list(@AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(service.list(principal.companyId()));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<QuickReplyResponse> create(@Valid @RequestBody QuickReplyRequest request,
                                                     @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(principal.companyId(), request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<QuickReplyResponse> update(@PathVariable UUID id,
                                                     @Valid @RequestBody QuickReplyRequest request,
                                                     @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(service.update(principal.companyId(), id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser principal) {
        service.delete(principal.companyId(), id);
        return ResponseEntity.noContent().build();
    }
}
