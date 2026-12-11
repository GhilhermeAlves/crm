package com.becommerce.crm.communication.omnichannel.web;

import com.becommerce.crm.communication.omnichannel.application.dto.MonitorArrivalResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.MonitorBoardResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.MonitorSummaryResponse;
import com.becommerce.crm.communication.omnichannel.application.service.MonitorService;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Painel ao vivo do atendimento. */
@RestController
@RequestMapping("/api/v1/omnichannel")
public class MonitorController {

    /** {@code paused} nulo = só o sinal de que a tela está aberta. */
    public record PresenceRequest(Boolean paused) {
    }

    public record PresenceResponse(boolean paused) {
    }

    private final MonitorService service;

    public MonitorController(MonitorService service) {
        this.service = service;
    }

    @GetMapping("/monitor/summary")
    @PreAuthorize("hasAuthority('omnichannel:monitor')")
    public ResponseEntity<MonitorSummaryResponse> summary(@AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(service.summary(principal.companyId()));
    }

    @GetMapping("/monitor/board")
    @PreAuthorize("hasAuthority('omnichannel:monitor')")
    public ResponseEntity<MonitorBoardResponse> board(@AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(service.board(principal.companyId()));
    }

    @GetMapping("/monitor/arrivals")
    @PreAuthorize("hasAuthority('omnichannel:monitor')")
    public ResponseEntity<List<MonitorArrivalResponse>> arrivals(@AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(service.arrivals(principal.companyId()));
    }

    @PutMapping("/presence")
    @PreAuthorize("hasAnyAuthority('omnichannel:send', 'omnichannel:takeover', 'omnichannel:update')")
    public ResponseEntity<PresenceResponse> presence(@RequestBody PresenceRequest request,
                                                     @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(new PresenceResponse(
                service.touch(principal.companyId(), principal.userId(), request.paused())));
    }
}
