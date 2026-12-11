package com.becommerce.crm.communication.omnichannel.web;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.MessageResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.OutboundFile;
import com.becommerce.crm.communication.omnichannel.application.port.input.OmnichannelInboxUseCase;
import com.becommerce.crm.communication.omnichannel.application.port.output.MessageMediaRepository.MediaFile;
import com.becommerce.crm.communication.omnichannel.application.service.MessageMediaService;
import com.becommerce.crm.communication.omnichannel.domain.MediaRules;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

/** Arquivos das conversas: enviar e abrir. */
@RestController
@RequestMapping("/api/v1/omnichannel/inbox/{conversationId}/messages")
public class MessageMediaController {

    private final OmnichannelInboxUseCase inbox;
    private final MessageMediaService media;

    public MessageMediaController(OmnichannelInboxUseCase inbox, MessageMediaService media) {
        this.inbox = inbox;
        this.media = media;
    }

    @PostMapping("/media")
    @PreAuthorize("hasAuthority('omnichannel:send')")
    public ResponseEntity<MessageResponse> send(@PathVariable UUID conversationId,
                                                @RequestParam("file") MultipartFile file,
                                                @RequestParam(required = false) String caption,
                                                @AuthenticationPrincipal CurrentUser principal) throws IOException {
        MessageResponse response = inbox.sendMedia(principal.companyId(), conversationId,
                new OutboundFile(file.getBytes(), file.getOriginalFilename(), caption),
                new Actor(principal.userId(), principal.displayName()));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /** Só tipos conhecidos abrem na tela; o resto é baixado (um HTML recebido não pode ser executado). */
    @GetMapping("/{messageId}/media")
    @PreAuthorize("hasAuthority('omnichannel:read')")
    public ResponseEntity<byte[]> open(@PathVariable UUID conversationId, @PathVariable UUID messageId,
                                       @AuthenticationPrincipal CurrentUser principal) {
        MediaFile file = media.open(principal.companyId(), conversationId, messageId);
        boolean inline = MediaRules.canShowInline(file.mimeType());
        ContentDisposition disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(file.fileName() == null ? "arquivo" : file.fileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(inline ? MediaType.parseMediaType(MediaRules.baseType(file.mimeType()))
                        : MediaType.APPLICATION_OCTET_STREAM)
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(file.data());
    }
}
