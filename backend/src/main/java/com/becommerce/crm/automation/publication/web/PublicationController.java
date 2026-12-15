package com.becommerce.crm.automation.publication.web;

import com.becommerce.crm.automation.publication.application.dto.PublicationMediaResponse;
import com.becommerce.crm.automation.publication.application.dto.PublicationResponse;
import com.becommerce.crm.automation.publication.application.dto.UpsertPublicationRequest;
import com.becommerce.crm.automation.publication.application.port.input.PublicationUseCase;
import com.becommerce.crm.automation.publication.domain.PublicationStatus;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/companies/{companyId}/publications")
public class PublicationController {

    private final PublicationUseCase publicationUseCase;

    public PublicationController(PublicationUseCase publicationUseCase) {
        this.publicationUseCase = publicationUseCase;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('publication:read')")
    public ResponseEntity<List<PublicationResponse>> list(
            @CurrentCompanyId("Você só pode acessar publicações da sua própria empresa.") UUID companyId,
            @RequestParam(required = false) PublicationStatus status,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(publicationUseCase.list(companyId, status, from, to, q));
    }

    @GetMapping("/counts")
    @PreAuthorize("hasAuthority('publication:read')")
    public ResponseEntity<PublicationUseCase.PublicationCountsResponse> counts(
            @CurrentCompanyId("Você só pode acessar publicações da sua própria empresa.") UUID companyId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        return ResponseEntity.ok(publicationUseCase.counts(companyId, from, to));
    }

    @GetMapping("/{publicationId}")
    @PreAuthorize("hasAuthority('publication:read')")
    public ResponseEntity<PublicationResponse> getById(
            @CurrentCompanyId("Você só pode acessar publicações da sua própria empresa.") UUID companyId,
            @PathVariable UUID publicationId) {
        return ResponseEntity.ok(publicationUseCase.getById(companyId, publicationId));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('publication:create') and (hasAuthority('publication:publish') "
            + "or (#request.publishNow() != true and #request.scheduledAt() == null))")
    public ResponseEntity<PublicationResponse> create(
            @CurrentCompanyId("Você só pode acessar publicações da sua própria empresa.") UUID companyId,
            @Valid @RequestBody UpsertPublicationRequest request,
            @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(publicationUseCase.create(companyId, request, principal.userId()));
    }

    @PutMapping("/{publicationId}")
    @PreAuthorize("hasAuthority('publication:update') and (hasAuthority('publication:publish') "
            + "or (#request.publishNow() != true and #request.scheduledAt() == null))")
    public ResponseEntity<PublicationResponse> update(
            @CurrentCompanyId("Você só pode acessar publicações da sua própria empresa.") UUID companyId,
            @PathVariable UUID publicationId,
            @Valid @RequestBody UpsertPublicationRequest request,
            @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(publicationUseCase.update(companyId, publicationId, request, principal.userId()));
    }

    @DeleteMapping("/{publicationId}")
    @PreAuthorize("hasAuthority('publication:delete')")
    public ResponseEntity<Void> delete(
            @CurrentCompanyId("Você só pode acessar publicações da sua própria empresa.") UUID companyId,
            @PathVariable UUID publicationId) {
        publicationUseCase.delete(companyId, publicationId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{publicationId}/publish")
    @PreAuthorize("hasAuthority('publication:publish')")
    public ResponseEntity<PublicationResponse> publish(
            @CurrentCompanyId("Você só pode acessar publicações da sua própria empresa.") UUID companyId,
            @PathVariable UUID publicationId,
            @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(publicationUseCase.publishNow(companyId, publicationId, principal.userId()));
    }

    @PostMapping(value = "/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('publication:create')")
    public ResponseEntity<PublicationMediaResponse> uploadMedia(
            @CurrentCompanyId("Você só pode acessar publicações da sua própria empresa.") UUID companyId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) UUID publicationId,
            @RequestParam(required = false) Integer width,
            @RequestParam(required = false) Integer height,
            @RequestParam(required = false) Integer durationSeconds,
            @AuthenticationPrincipal CurrentUser principal) throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED).body(publicationUseCase.uploadMedia(companyId, publicationId,
                file.getBytes(), file.getOriginalFilename(), file.getContentType(), width, height, durationSeconds, principal.userId()));
    }
}
