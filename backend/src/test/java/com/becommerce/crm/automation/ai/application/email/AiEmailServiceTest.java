package com.becommerce.crm.automation.ai.application.email;

import com.becommerce.crm.masterdata.company.mail.CompanyMailService;
import com.becommerce.crm.masterdata.contact.profile.application.service.MessagingConsentPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiEmailServiceTest {

    private final UUID companyId = UUID.randomUUID();
    private final UUID contactId = UUID.randomUUID();
    private final AiEmailWriter writer = mock(AiEmailWriter.class);
    private final EmailContextReader contexts = mock(EmailContextReader.class);
    private final EmailUnsubscribeTokens tokens = mock(EmailUnsubscribeTokens.class);
    private final CompanyMailService mail = mock(CompanyMailService.class);
    private final MessagingConsentPolicy consent = mock(MessagingConsentPolicy.class);
    private final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
    private AiEmailService service;

    @BeforeEach
    void setUp() {
        service = new AiEmailService(writer, contexts, tokens, mail, consent, jdbc);
        when(mail.isConfigured(companyId)).thenReturn(true);
        when(consent.blocked(any(), any(), any())).thenReturn(Optional.empty());
    }

    @SuppressWarnings("unchecked")
    private void contact(String email, LocalDateTime optOutAt, String phone) {
        when(jdbc.query(anyString(), anyMap(), any(RowMapper.class)))
                .thenReturn(List.of(new AiEmailService.Recipient(email, optOutAt, phone, "Praia Clube")));
    }

    @Test
    void htmlEscapesTheAiTextAndAddsTheUnsubscribeFooter() {
        String html = AiEmailService.html("Oi <b>Raquel</b>\n\nSegundo parágrafo", "Praia Clube", "https://x/descadastro?t=1");
        assertThat(html).contains("Oi &lt;b&gt;Raquel&lt;/b&gt;").contains("<p>Segundo parágrafo</p>")
                .contains("https://x/descadastro?t=1").contains("Praia Clube");
    }

    @Test
    void blockedWhenNoEmailOptedOutDeniedOrNoSmtp() {
        // sem SMTP
        when(mail.isConfigured(companyId)).thenReturn(false);
        contact("r@x.com", null, "34999990000");
        assertThat(service.blockedReason(companyId, contactId)).contains("Configure o e-mail da empresa.");
        when(mail.isConfigured(companyId)).thenReturn(true);

        // contato sem e-mail
        contact("  ", null, "34999990000");
        assertThat(service.blockedReason(companyId, contactId)).contains("Contato sem e-mail.");
        contact(null, null, "34999990000");
        assertThat(service.blockedReason(companyId, contactId)).contains("Contato sem e-mail.");

        // descadastrado
        contact("r@x.com", LocalDateTime.now(), "34999990000");
        assertThat(service.blockedReason(companyId, contactId))
                .contains("O contato pediu para não receber e-mails.");

        // consentimento recusado
        contact("r@x.com", null, "34999990000");
        when(consent.blocked(companyId, contactId, "34999990000")).thenReturn(Optional.of("Consentimento recusado."));
        assertThat(service.blockedReason(companyId, contactId)).contains("Consentimento recusado.");

        // liberado
        when(consent.blocked(companyId, contactId, "34999990000")).thenReturn(Optional.empty());
        assertThat(service.blockedReason(companyId, contactId)).isEmpty();
    }

    @Test
    void sendGoesThroughCompanyMailWithFooterLink() {
        contact("r@x.com", null, null);
        when(tokens.link(companyId, contactId)).thenReturn("https://x/descadastro?t=abc");
        service.send(companyId, contactId, new EmailDraft("Assunto", "Corpo"));
        verify(mail).sendMarketing(eq(companyId), eq("r@x.com"), eq("Assunto"),
                contains("https://x/descadastro?t=abc"), eq("https://x/descadastro?t=abc"));
    }

    @Test
    void blockedSendThrowsAndDoesNotCallSmtp() {
        contact("r@x.com", LocalDateTime.now(), null);
        assertThatThrownBy(() -> service.send(companyId, contactId, new EmailDraft("A", "B")))
                .isInstanceOf(EmailBlockedException.class)
                .hasMessage("O contato pediu para não receber e-mails.");
        verify(mail, never()).sendMarketing(any(), any(), any(), any(), any());
    }
}
