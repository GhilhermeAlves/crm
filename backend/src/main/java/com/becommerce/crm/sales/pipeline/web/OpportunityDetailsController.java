package com.becommerce.crm.sales.pipeline.web;

import com.becommerce.crm.sales.pipeline.application.dto.AddItemRequest;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityDetails;
import com.becommerce.crm.sales.pipeline.application.dto.UpdateItemRequest;
import com.becommerce.crm.sales.pipeline.application.service.OpportunityDetailsService;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Ficha da oportunidade e os produtos dela. */
@RestController
@RequestMapping("/api/v1/companies/{companyId}/opportunities/{opportunityId}")
public class OpportunityDetailsController {

    private static final String DENIED = "Você só pode acessar oportunidades da sua própria empresa.";

    private final OpportunityDetailsService service;

    public OpportunityDetailsController(OpportunityDetailsService service) {
        this.service = service;
    }

    @GetMapping("/details")
    @PreAuthorize("hasAuthority('opportunity:read')")
    public OpportunityDetails details(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID opportunityId,
                                      @AuthenticationPrincipal CurrentUser principal) {
        return service.details(companyId, opportunityId, canSeeConversations(principal));
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('opportunity:update')")
    public void addItem(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID opportunityId,
                        @Valid @RequestBody AddItemRequest request, @AuthenticationPrincipal CurrentUser principal) {
        service.addItem(companyId, opportunityId, request, principal.userId());
    }

    @PutMapping("/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('opportunity:update')")
    public void updateItem(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID opportunityId,
                           @PathVariable UUID itemId, @Valid @RequestBody UpdateItemRequest request,
                           @AuthenticationPrincipal CurrentUser principal) {
        service.updateItem(companyId, opportunityId, itemId, request, principal.userId());
    }

    @DeleteMapping("/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('opportunity:update')")
    public void removeItem(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID opportunityId,
                           @PathVariable UUID itemId, @AuthenticationPrincipal CurrentUser principal) {
        service.removeItem(companyId, opportunityId, itemId, principal.userId());
    }

    private static boolean canSeeConversations(CurrentUser principal) {
        return principal.permissions().contains("omnichannel:read") || principal.roles().contains("CRM_ADMIN")
                || principal.roles().contains("SUPER_ADMIN");
    }
}
