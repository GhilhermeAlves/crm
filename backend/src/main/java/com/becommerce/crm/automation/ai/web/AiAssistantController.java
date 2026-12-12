package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.automation.ai.application.dto.AiChatRequest;
import com.becommerce.crm.automation.ai.application.dto.AiChatResponse;
import com.becommerce.crm.automation.ai.application.port.input.AiAssistantUseCase;
import com.becommerce.crm.automation.ai.application.service.AiFileReader;
import com.becommerce.crm.identity.domain.exception.CrmAccessDeniedException;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import java.io.IOException;

/**
 * Chat do assistente de IA (AI-01). O usuário e a empresa ativa são resolvidos
 * do {@code CurrentUser} autenticado (JWT) — nunca do payload. Exige a
 * permissão {@code ai:chat}.
 */
@RestController
public class AiAssistantController {

    private final AiAssistantUseCase aiAssistantUseCase;
    private final AiFileReader fileReader;

    public AiAssistantController(AiAssistantUseCase aiAssistantUseCase, AiFileReader fileReader) {
        this.aiAssistantUseCase = aiAssistantUseCase;
        this.fileReader = fileReader;
    }

    @PostMapping("/api/v1/ai/chat")
    @PreAuthorize("hasAuthority('ai:chat')")
    public ResponseEntity<AiChatResponse> chat(@RequestBody AiChatRequest request,
                                               @AuthenticationPrincipal CurrentUser principal) {
        if (principal.companyId() == null) {
            throw new CrmAccessDeniedException("Você precisa de uma empresa ativa para usar a IA.");
        }
        AiChatResponse response = aiAssistantUseCase.chat(principal.companyId(), principal.userId(),
                principal.permissions(), request);
        return ResponseEntity.ok(response);
    }

    /**
     * Pergunta ao Léo com um PDF ou imagem anexado. O arquivo é lido e o conteúdo
     * entra na mensagem; o arquivo em si não é guardado (salvar é uma ação à parte).
     */
    @PostMapping(value = "/api/v1/ai/chat/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('ai:chat')")
    public ResponseEntity<AiChatResponse> chatWithFile(@RequestPart("file") MultipartFile file,
                                                       @RequestPart("request") AiChatRequest request,
                                                       @AuthenticationPrincipal CurrentUser principal)
            throws IOException {
        if (principal.companyId() == null) {
            throw new CrmAccessDeniedException("Você precisa de uma empresa ativa para usar a IA.");
        }
        String content = fileReader.read(file.getBytes(), file.getContentType(), file.getOriginalFilename());
        AiChatRequest withFile = new AiChatRequest(
                AiFileReader.compose(request.message(), file.getOriginalFilename(), content),
                request.conversationId(), request.context());
        return ResponseEntity.ok(aiAssistantUseCase.chat(principal.companyId(), principal.userId(),
                principal.permissions(), withFile));
    }
}
