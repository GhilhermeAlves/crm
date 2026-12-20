package com.becommerce.crm.automation.ai.application.email;

import com.becommerce.crm.masterdata.company.mail.CompanyMailService;
import com.becommerce.crm.masterdata.contact.profile.application.service.MessagingConsentPolicy;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** Escreve (Eva), confere bloqueios e envia pela conta da empresa. Tenant já setado por quem chama. */
@Service
public class AiEmailService {

    public record Sample(String contactName, String subject, String body) {
    }

    record Recipient(String email, LocalDateTime optOutAt, String phone, String companyName) {
    }

    private final AiEmailWriter writer;
    private final EmailContextReader contexts;
    private final EmailUnsubscribeTokens tokens;
    private final CompanyMailService mail;
    private final MessagingConsentPolicy consent;
    private final NamedParameterJdbcTemplate jdbc;

    public AiEmailService(AiEmailWriter writer, EmailContextReader contexts, EmailUnsubscribeTokens tokens,
                          CompanyMailService mail, MessagingConsentPolicy consent, NamedParameterJdbcTemplate jdbc) {
        this.writer = writer;
        this.contexts = contexts;
        this.tokens = tokens;
        this.mail = mail;
        this.consent = consent;
        this.jdbc = jdbc;
    }

    public Optional<String> blockedReason(UUID companyId, UUID contactId) {
        if (!mail.isConfigured(companyId)) {
            return Optional.of("Configure o e-mail da empresa.");
        }
        Optional<Recipient> r = recipient(companyId, contactId);
        if (r.isEmpty() || r.get().email() == null || r.get().email().isBlank()) {
            return Optional.of("Contato sem e-mail.");
        }
        if (r.get().optOutAt() != null) {
            return Optional.of("O contato pediu para não receber e-mails.");
        }
        return consent.blocked(companyId, contactId, r.get().phone());
    }

    public EmailDraft draft(UUID companyId, UUID agentProfileId, String objective, UUID contactId,
                            UUID opportunityId, String previousSubject) {
        EmailContext ctx = contexts.read(companyId, contactId, opportunityId).withPreviousSubject(previousSubject);
        return writer.write(companyId, agentProfileId, objective, ctx);
    }

    public Sample sample(UUID companyId, UUID agentProfileId, String objective, UUID contactId, UUID opportunityId) {
        EmailContext ctx = contactId == null ? contexts.sample(companyId)
                : contexts.read(companyId, contactId, opportunityId);
        EmailDraft d = writer.write(companyId, agentProfileId, objective, ctx);
        return new Sample(ctx.fullName(), d.subject(), d.body());
    }

    public void send(UUID companyId, UUID contactId, EmailDraft draft) {
        blockedReason(companyId, contactId).ifPresent(reason -> {
            throw new EmailBlockedException(reason);
        });
        Recipient r = recipient(companyId, contactId).orElseThrow();
        String link = tokens.link(companyId, contactId);
        mail.sendMarketing(companyId, r.email(), draft.subject(), html(draft.body(), r.companyName(), link), link);
    }

    static String html(String body, String companyName, String unsubscribeUrl) {
        String paragraphs = Arrays.stream(body.split("\\n\\s*\\n"))
                .map(p -> "<p>" + escape(p.strip()).replace("\n", "<br>") + "</p>")
                .collect(Collectors.joining("\n"));
        String sender = companyName == null ? "" : escape(companyName);
        return """
                <div style="font-family:Arial,sans-serif;font-size:15px;line-height:1.5;color:#1a1a1a">
                %s
                <hr style="border:none;border-top:1px solid #ddd;margin:24px 0 12px">
                <p style="font-size:12px;color:#777">%s · Não quer mais receber nossos e-mails?
                <a href="%s">Clique aqui</a>.</p>
                </div>""".formatted(paragraphs, sender, escape(unsubscribeUrl));
    }

    /** Escapa só o necessário; acentos seguem como estão (o e-mail é UTF-8). */
    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private Optional<Recipient> recipient(UUID companyId, UUID contactId) {
        List<Recipient> rows = jdbc.query("""
                SELECT c.email, c.email_opt_out_at, COALESCE(NULLIF(c.mobile, ''), NULLIF(c.phone, '')) AS phone,
                       (SELECT COALESCE(NULLIF(trading_name, ''), legal_name) FROM companies WHERE id = :c) AS company
                  FROM contacts c WHERE c.company_id = :c AND c.id = :id AND c.deleted_at IS NULL""",
                Map.of("c", companyId, "id", contactId),
                (rs, n) -> new Recipient(rs.getString("email"),
                        rs.getTimestamp("email_opt_out_at") == null ? null
                                : rs.getTimestamp("email_opt_out_at").toLocalDateTime(),
                        rs.getString("phone"), rs.getString("company")));
        return rows.stream().findFirst();
    }
}
