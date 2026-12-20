package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.automation.ai.application.email.EmailUnsubscribeTokens;
import com.becommerce.crm.shared.web.handler.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PublicEmailUnsubscribeControllerTest {

    @Mock private EmailUnsubscribeTokens tokens;
    @Mock private NamedParameterJdbcTemplate jdbc;
    @InjectMocks private PublicEmailUnsubscribeController controller;

    private MockMvc mvc;
    private final UUID companyId = UUID.randomUUID();
    private final UUID contactId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void validTokenMarksOptOutAndIsIdempotent() throws Exception {
        when(tokens.parse("ok")).thenReturn(Optional.of(new EmailUnsubscribeTokens.Target(companyId, contactId)));
        mvc.perform(post("/api/v1/public/email/unsubscribe").contentType(APPLICATION_JSON).content("{\"token\":\"ok\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/public/email/unsubscribe").contentType(APPLICATION_JSON).content("{\"token\":\"ok\"}"))
                .andExpect(status().isNoContent());
        verify(jdbc, times(2)).update(contains("email_opt_out_at = COALESCE(email_opt_out_at"), any(Map.class));
    }

    @Test
    void invalidTokenIs400() throws Exception {
        when(tokens.parse("x")).thenReturn(Optional.empty());
        mvc.perform(post("/api/v1/public/email/unsubscribe").contentType(APPLICATION_JSON).content("{\"token\":\"x\"}"))
                .andExpect(status().isBadRequest());
        verify(jdbc, never()).update(any(String.class), any(Map.class));
    }
}
