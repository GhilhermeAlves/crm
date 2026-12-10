package com.becommerce.crm.masterdata.contact.profile.web;

import com.becommerce.crm.masterdata.contact.profile.application.dto.ContactProfileRequest;
import com.becommerce.crm.masterdata.contact.profile.application.dto.ContactProfileResponse;
import com.becommerce.crm.masterdata.contact.profile.application.dto.ContactTagResponse;
import com.becommerce.crm.masterdata.contact.profile.application.dto.ContactTagsRequest;
import com.becommerce.crm.masterdata.contact.profile.application.service.ContactProfileService;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Ficha de relacionamento do cliente e etiquetas. */
@RestController
@RequestMapping("/api/v1/companies/{companyId}")
public class ContactProfileController {

    private static final String OWN_COMPANY = "Você só pode acessar contatos da sua própria empresa.";

    private final ContactProfileService service;

    public ContactProfileController(ContactProfileService service) {
        this.service = service;
    }

    @GetMapping("/contacts/{contactId}/profile")
    @PreAuthorize("hasAuthority('contact:read')")
    public ResponseEntity<ContactProfileResponse> get(@CurrentCompanyId(OWN_COMPANY) UUID companyId,
                                                      @PathVariable UUID contactId) {
        return ResponseEntity.ok(service.get(companyId, contactId));
    }

    @PutMapping("/contacts/{contactId}/profile")
    @PreAuthorize("hasAuthority('contact:update')")
    public ResponseEntity<ContactProfileResponse> update(@CurrentCompanyId(OWN_COMPANY) UUID companyId,
                                                         @PathVariable UUID contactId,
                                                         @Valid @RequestBody ContactProfileRequest request,
                                                         @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(service.update(companyId, contactId, request, principal.userId(),
                principal.displayName()));
    }

    @PutMapping("/contacts/{contactId}/tags")
    @PreAuthorize("hasAuthority('contact:update')")
    public ResponseEntity<List<ContactTagResponse>> setTags(@CurrentCompanyId(OWN_COMPANY) UUID companyId,
                                                            @PathVariable UUID contactId,
                                                            @Valid @RequestBody ContactTagsRequest request) {
        return ResponseEntity.ok(service.setTags(companyId, contactId, request.names()));
    }

    @GetMapping("/contact-tags")
    @PreAuthorize("hasAuthority('contact:read')")
    public ResponseEntity<List<ContactTagResponse>> tagsInUse(@CurrentCompanyId(OWN_COMPANY) UUID companyId) {
        return ResponseEntity.ok(service.tagsInUse(companyId));
    }
}
