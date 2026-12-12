package com.becommerce.crm.communication.omnichannel.web;

import com.becommerce.crm.communication.omnichannel.application.service.ConversationBackfillService;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Preenche leads, nome e foto das conversas antigas da empresa ativa. */
@RestController
@RequestMapping("/api/v1/omnichannel/conversations/backfill")
public class ConversationBackfillController {

    private final ConversationBackfillService backfill;

    public ConversationBackfillController(ConversationBackfillService backfill) {
        this.backfill = backfill;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public ResponseEntity<ConversationBackfillService.Result> run(@AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(backfill.run(principal.companyId()));
    }
}
