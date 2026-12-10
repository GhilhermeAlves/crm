package com.becommerce.crm.communication.omnichannel.web;

import com.becommerce.crm.communication.omnichannel.application.dto.CloseReasonRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.CloseReasonResponse;
import com.becommerce.crm.communication.omnichannel.application.service.CloseReasonService;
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

/** Motivos de finalização. Leitura para quem vê o Inbox; cadastro para quem gerencia. */
@RestController
@RequestMapping("/api/v1/omnichannel/close-reasons")
public class CloseReasonController {

    private final CloseReasonService service;

    public CloseReasonController(CloseReasonService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<List<CloseReasonResponse>> list(@AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(service.list(principal.companyId()));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<CloseReasonResponse> create(@Valid @RequestBody CloseReasonRequest request,
                                                      @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.create(principal.companyId(), request.name()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<CloseReasonResponse> rename(@PathVariable UUID id,
                                                      @Valid @RequestBody CloseReasonRequest request,
                                                      @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(service.rename(principal.companyId(), id, request.name()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal CurrentUser principal) {
        service.delete(principal.companyId(), id);
        return ResponseEntity.noContent().build();
    }
}
