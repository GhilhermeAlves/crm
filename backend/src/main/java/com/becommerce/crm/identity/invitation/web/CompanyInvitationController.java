package com.becommerce.crm.identity.invitation.web;

import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.DocumentDownloadRequest;
import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.DocumentView;
import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.ModuleRequest;
import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.ModuleRequestResponse;
import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.PasswordUpdateRequest;
import com.becommerce.crm.identity.invitation.application.service.CompanyInvitationDocumentService;
import com.becommerce.crm.masterdata.storage.application.dto.StorageDownload;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import java.nio.charset.StandardCharsets;
import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.AcceptRequest;
import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.CreateRequest;
import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.DocumentReadResponse;
import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.LinkResponse;
import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.PreviewResponse;
import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.RegisterRequest;
import com.becommerce.crm.identity.invitation.application.dto.CompanyInvitationDtos.Response;
import com.becommerce.crm.identity.invitation.application.service.CompanyDocumentReader;
import com.becommerce.crm.identity.invitation.application.service.CompanyInvitationService;
import com.becommerce.crm.identity.invitation.application.service.CompanyInvitationSignupService;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Convite de criação de empresa (V123). Administração exclusiva do SUPER_ADMIN;
 * prévia e cadastro são públicos (token) e o aceite exige login com o e-mail
 * do convite.
 */
@RestController
@RequestMapping("/api/v1/company-invitations")
public class CompanyInvitationController {

    private final CompanyInvitationService invitationService;
    private final CompanyInvitationSignupService signupService;
    private final CompanyDocumentReader documentReader;
    private final CompanyInvitationDocumentService documentService;

    public CompanyInvitationController(CompanyInvitationService invitationService,
                                       CompanyInvitationSignupService signupService,
                                       CompanyDocumentReader documentReader,
                                       CompanyInvitationDocumentService documentService) {
        this.invitationService = invitationService;
        this.signupService = signupService;
        this.documentReader = documentReader;
        this.documentService = documentService;
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<LinkResponse> create(@Valid @RequestBody CreateRequest request,
                                               @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(invitationService.create(principal.companyId(), request, principal.userId()));
    }

    /**
     * Lê o cartão CNPJ, a CNH ou o comprovante de CPF (PDF com texto) e devolve
     * os campos da empresa para adiantar no convite. Nada é gravado.
     */
    @PostMapping(value = "/read-document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<DocumentReadResponse> readDocument(@RequestPart("file") MultipartFile file)
            throws IOException {
        return ResponseEntity.ok(documentReader.read(file.getBytes()));
    }

    /** Mostra o botão "Enviar por WhatsApp" no convite só quando a empresa tem canal conectado. */
    @GetMapping("/whatsapp-available")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Map<String, Boolean>> whatsAppAvailable(@AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(Map.of("available", invitationService.whatsAppAvailable(principal.companyId())));
    }

    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<Response>> list(@AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(invitationService.list(principal.companyId()));
    }

    @DeleteMapping("/{invitationId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Void> revoke(@PathVariable UUID invitationId,
                                       @AuthenticationPrincipal CurrentUser principal) {
        invitationService.revoke(principal.companyId(), invitationId);
        return ResponseEntity.noContent().build();
    }

    /** Exclui de vez um convite já revogado (some da lista). */
    @DeleteMapping("/{invitationId}/permanent")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable UUID invitationId,
                                       @AuthenticationPrincipal CurrentUser principal) {
        invitationService.delete(principal.companyId(), invitationId, principal.userId());
        return ResponseEntity.noContent().build();
    }

    /** Novo link (o anterior deixa de valer). {@code send=true}: reenviar por e-mail. */
    @PostMapping("/{invitationId}/regenerate")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<LinkResponse> regenerate(@PathVariable UUID invitationId,
                                                   @RequestParam(defaultValue = "false") boolean send,
                                                   @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(invitationService.regenerate(principal.companyId(), invitationId, send));
    }

    /** Documentos adiantados no convite (PDF, JPG ou PNG até 10 MB); o convidado confere no aceite. */
    @PostMapping(value = "/{invitationId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<DocumentView> uploadDocument(@PathVariable UUID invitationId,
                                                       @RequestPart("file") MultipartFile file,
                                                       @AuthenticationPrincipal CurrentUser principal)
            throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED).body(documentService.upload(principal.companyId(),
                invitationId, file.getOriginalFilename(), file.getBytes(), principal.userId()));
    }

    @GetMapping("/{invitationId}/documents")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<DocumentView>> listDocuments(@PathVariable UUID invitationId,
                                                            @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(documentService.list(principal.companyId(), invitationId));
    }

    @DeleteMapping("/{invitationId}/documents/{documentId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Void> deleteDocument(@PathVariable UUID invitationId, @PathVariable UUID documentId,
                                               @AuthenticationPrincipal CurrentUser principal) {
        documentService.delete(principal.companyId(), invitationId, documentId);
        return ResponseEntity.noContent().build();
    }

    /** Público: o convidado baixa um documento do convite. O token vai no corpo, não na URL. */
    @PostMapping("/documents/{documentId}/download")
    public ResponseEntity<byte[]> downloadDocument(
            @PathVariable UUID documentId,
            @Valid @RequestBody DocumentDownloadRequest request,
            @RequestHeader(value = "X-Real-IP", required = false) String realIp) {
        StorageDownload file = signupService.downloadDocument(request.token(), documentId, clientKey(realIp));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.data());
    }

    /** Público: o convidado pede um módulo não assinado; nada é ativado (e-mail a quem convidou). */
    @PostMapping("/module-request")
    public ResponseEntity<ModuleRequestResponse> requestModule(
            @Valid @RequestBody ModuleRequest request,
            @RequestHeader(value = "X-Real-IP", required = false) String realIp) {
        return ResponseEntity.ok(signupService.requestModule(request, clientKey(realIp)));
    }

    /** Conta que já existia: senha nova obrigatória, logado com o e-mail do convite. */
    @PostMapping("/password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> updatePassword(@Valid @RequestBody PasswordUpdateRequest request,
                                               @AuthenticationPrincipal CurrentUser principal) {
        invitationService.updatePassword(request.token(), request.newPassword(), principal.userId());
        return ResponseEntity.noContent().build();
    }

    /** Público: prévia em /convite-empresa/{token}. */
    @GetMapping("/preview")
    public ResponseEntity<PreviewResponse> preview(
            @RequestParam String token,
            @RequestHeader(value = "X-Real-IP", required = false) String realIp) {
        return ResponseEntity.ok(signupService.preview(token, clientKey(realIp)));
    }

    /** Público: cria a conta e a empresa de quem ainda não tem conta. */
    @PostMapping("/register")
    public ResponseEntity<Response> register(
            @Valid @RequestBody RegisterRequest request,
            @RequestHeader(value = "X-Real-IP", required = false) String realIp) {
        return ResponseEntity.status(HttpStatus.CREATED).body(signupService.register(request, clientKey(realIp)));
    }

    @PostMapping("/accept")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Response> accept(@Valid @RequestBody AcceptRequest request,
                                           @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(invitationService.accept(request.token(), request.company(), principal.userId()));
    }

    private static String clientKey(String realIp) {
        return realIp != null && !realIp.isBlank() ? realIp : "unknown";
    }
}
