package com.becommerce.crm.communication.omnichannel.web;

import com.becommerce.crm.communication.omnichannel.application.dto.SlaPolicyDto;
import com.becommerce.crm.communication.omnichannel.application.service.SlaService;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Prazos de resposta: a política padrão e as dos setores. */
@RestController
@RequestMapping("/api/v1/omnichannel/sla-policies")
public class SlaPolicyController {

    private final SlaService service;

    public SlaPolicyController(SlaService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<List<SlaPolicyDto>> list(@AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(service.list(principal.companyId()));
    }

    /** Cria ou substitui; sem {@code queueId}, é a padrão. */
    @PutMapping
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<SlaPolicyDto> save(@Valid @RequestBody SlaPolicyDto request,
                                             @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(service.save(principal.companyId(), request));
    }

    @DeleteMapping("/{queueId}")
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<Void> delete(@PathVariable UUID queueId, @AuthenticationPrincipal CurrentUser principal) {
        service.deleteQueuePolicy(principal.companyId(), queueId);
        return ResponseEntity.noContent().build();
    }
}
