package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.automation.ai.application.dto.AiChatRequest;
import com.becommerce.crm.automation.ai.application.dto.AiChatResponse;
import com.becommerce.crm.automation.ai.application.port.input.AiAssistantUseCase;
import com.becommerce.crm.automation.ai.application.service.AiFileReader;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import com.becommerce.crm.shared.web.handler.GlobalExceptionHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AiAssistantControllerTest {

    private static final UUID COMPANY_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final UUID USER_ID = UUID.fromString("974bbedb-298d-4ec6-a037-514b24c248e4");

    @Mock private AiAssistantUseCase aiAssistantUseCase;
    @Mock private AiFileReader fileReader;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        AiAssistantController controller = new AiAssistantController(aiAssistantUseCase, fileReader);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void login(List<String> permissions) {
        CurrentUser principal = new CurrentUser(
                USER_ID, "admin@empresa.com", COMPANY_ID, COMPANY_ID,
                List.of("ADMIN"), permissions,
                "keycloak-sub", null, "keycloak", "Admin", "ADMIN");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        principal, null,
                        principal.permissions().stream().map(SimpleGrantedAuthority::new).toList()));
    }

    @Test
    void shouldChat() throws Exception {
        login(List.of("ai:chat"));
        UUID convId = UUID.randomUUID();
        when(aiAssistantUseCase.chat(eq(COMPANY_ID), eq(USER_ID), eq(List.of("ai:chat")),
                any(AiChatRequest.class))).thenReturn(new AiChatResponse(convId, "Resposta.", "FAKE"));

        mockMvc.perform(post("/api/v1/ai/chat")
                        .contentType("application/json")
                        .content("{\"message\":\"Como está esse cliente?\","
                                + "\"context\":{\"screen\":\"customer360\",\"recordId\":\"" + UUID.randomUUID() + "\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Resposta."))
                .andExpect(jsonPath("$.provider").value("FAKE"))
                .andExpect(jsonPath("$.conversationId").value(convId.toString()));
    }

    @Test
    void shouldDenyWhenNoCompany() throws Exception {
        login(List.of("ai:chat"));
        CurrentUser noCompany = new CurrentUser(
                USER_ID, "admin@empresa.com", null, null,
                List.of(), List.of("ai:chat"),
                "keycloak-sub", null, "keycloak", "Admin", null);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        noCompany, null,
                        noCompany.permissions().stream().map(SimpleGrantedAuthority::new).toList()));

        mockMvc.perform(post("/api/v1/ai/chat")
                        .contentType("application/json")
                        .content("{\"message\":\"oi\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CRM_ACCESS_DENIED"));
    }

    @Test
    void chatComArquivo_leOArquivoEMandaOConteudoJuntoComAPergunta() throws Exception {
        login(List.of("ai:chat"));
        UUID convId = UUID.randomUUID();
        byte[] pdf = "%PDF-1.4".getBytes();
        when(fileReader.read(any(), eq("application/pdf"), eq("contrato.pdf"))).thenReturn("Cláusula 1: prazo de 12 meses.");
        when(aiAssistantUseCase.chat(eq(COMPANY_ID), eq(USER_ID), eq(List.of("ai:chat")), any(AiChatRequest.class)))
                .thenReturn(new AiChatResponse(convId, "O prazo é de 12 meses.", "FAKE"));

        mockMvc.perform(multipart("/api/v1/ai/chat/file")
                        .file(new MockMultipartFile("file", "contrato.pdf", "application/pdf", pdf))
                        .file(new MockMultipartFile("request", "", "application/json",
                                "{\"message\":\"Qual o prazo?\"}".getBytes())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("O prazo é de 12 meses."));

        ArgumentCaptor<AiChatRequest> sent = ArgumentCaptor.forClass(AiChatRequest.class);
        verify(aiAssistantUseCase).chat(eq(COMPANY_ID), eq(USER_ID), eq(List.of("ai:chat")), sent.capture());
        String message = sent.getValue().message();
        assertTrue(message.startsWith("Qual o prazo?\n\n[Arquivo: contrato.pdf]\n"));
        assertTrue(message.endsWith("Cláusula 1: prazo de 12 meses."));
    }
}
