package com.becommerce.crm.sales.followup.web;

import com.becommerce.crm.sales.followup.application.service.FollowUpSequenceStepService;
import com.becommerce.crm.sales.followup.application.service.FollowUpSequenceStepService.Step;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Passos das sequências de follow-up e aplicação numa conversa (V208). */
@RestController
@RequestMapping("/api/v1/omnichannel/follow-up-sequences/{sequenceId}")
public class FollowUpSequenceStepController {

    private final FollowUpSequenceStepService steps;

    public FollowUpSequenceStepController(FollowUpSequenceStepService steps) {
        this.steps = steps;
    }

    @GetMapping("/steps")
    @PreAuthorize("hasAuthority('omnichannel:followup:sequence:read')")
    public List<Step> list(@PathVariable UUID sequenceId, @AuthenticationPrincipal CurrentUser principal) {
        return steps.list(principal.companyId(), sequenceId);
    }

    @PutMapping("/steps")
    @PreAuthorize("hasAuthority('omnichannel:followup:sequence')")
    public List<Step> save(@PathVariable UUID sequenceId, @Valid @RequestBody List<@Valid Step> body,
                           @AuthenticationPrincipal CurrentUser principal) {
        return steps.replace(principal.companyId(), sequenceId, body);
    }

    @PostMapping("/apply")
    @PreAuthorize("hasAuthority('omnichannel:followup:sequence')")
    public Map<String, Integer> apply(@PathVariable UUID sequenceId, @RequestParam UUID conversationId,
                                      @AuthenticationPrincipal CurrentUser principal) {
        return Map.of("scheduled", steps.apply(principal.companyId(), sequenceId, conversationId));
    }
}
