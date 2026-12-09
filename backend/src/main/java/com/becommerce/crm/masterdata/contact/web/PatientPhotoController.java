package com.becommerce.crm.masterdata.contact.web;

import com.becommerce.crm.masterdata.contact.application.dto.response.ContactResponse;
import com.becommerce.crm.masterdata.contact.application.service.ContactService;
import com.becommerce.crm.masterdata.storage.application.dto.StorageDownload;
import com.becommerce.crm.masterdata.storage.application.dto.StorageResponse;
import com.becommerce.crm.masterdata.storage.application.port.input.StorageUseCase;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;

/**
 * Foto do paciente (avatar da ficha). O arquivo fica em {@code storage_objects}
 * sem vínculo de contato, para não aparecer na aba Arquivos; o id vai em
 * {@code contacts.photo_storage_id} (V105).
 */
@RestController
@RequestMapping("/api/v1/companies/{companyId}/patients/{patientId}/photo")
public class PatientPhotoController {

    private static final String OWN_COMPANY = "Você só pode acessar pacientes da sua própria empresa.";
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final Set<String> TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final ContactService contactService;
    private final StorageUseCase storageUseCase;

    public PatientPhotoController(ContactService contactService, StorageUseCase storageUseCase) {
        this.contactService = contactService;
        this.storageUseCase = storageUseCase;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('contact:read')")
    public ResponseEntity<byte[]> get(
            @CurrentCompanyId(OWN_COMPANY) UUID companyId,
            @PathVariable UUID patientId) {
        UUID photoId = contactService.getPatientPhotoId(companyId, patientId);
        if (photoId == null) return ResponseEntity.noContent().build();
        StorageDownload file = storageUseCase.download(companyId, photoId);
        MediaType type = file.contentType() == null
                ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(file.contentType());
        return ResponseEntity.ok().contentType(type).body(file.data());
    }

    @PutMapping
    @PreAuthorize("hasAuthority('contact:update')")
    public ResponseEntity<ContactResponse> upload(
            @CurrentCompanyId(OWN_COMPANY) UUID companyId,
            @PathVariable UUID patientId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal CurrentUser principal) throws IOException {
        if (file.isEmpty() || file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A foto deve ter até 5 MB.");
        }
        if (file.getContentType() == null || !TYPES.contains(file.getContentType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Envie uma foto JPG, PNG ou WEBP.");
        }
        UUID previous = contactService.getPatientPhotoId(companyId, patientId);
        StorageResponse saved = storageUseCase.upload(
                companyId, file.getOriginalFilename(), file.getContentType(), file.getBytes(), principal.userId());
        ContactResponse response = contactService.setPatientPhoto(companyId, patientId, saved.id());
        if (previous != null) storageUseCase.delete(companyId, previous);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping
    @PreAuthorize("hasAuthority('contact:update')")
    public ResponseEntity<ContactResponse> delete(
            @CurrentCompanyId(OWN_COMPANY) UUID companyId,
            @PathVariable UUID patientId) {
        UUID previous = contactService.getPatientPhotoId(companyId, patientId);
        ContactResponse response = contactService.setPatientPhoto(companyId, patientId, null);
        if (previous != null) storageUseCase.delete(companyId, previous);
        return ResponseEntity.ok(response);
    }
}
