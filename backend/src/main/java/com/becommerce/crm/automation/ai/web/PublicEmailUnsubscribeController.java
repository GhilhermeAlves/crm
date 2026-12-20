package com.becommerce.crm.automation.ai.web;

import com.becommerce.crm.automation.ai.application.email.EmailUnsubscribeTokens;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/** Link do rodapé dos e-mails: a pessoa deixa de receber e-mails da empresa (WhatsApp continua). */
@RestController
public class PublicEmailUnsubscribeController {

    public record UnsubscribeRequest(String token) {
    }

    private final EmailUnsubscribeTokens tokens;
    private final NamedParameterJdbcTemplate jdbc;

    public PublicEmailUnsubscribeController(EmailUnsubscribeTokens tokens, NamedParameterJdbcTemplate jdbc) {
        this.tokens = tokens;
        this.jdbc = jdbc;
    }

    @PostMapping("/api/v1/public/email/unsubscribe")
    public ResponseEntity<Void> unsubscribe(@RequestBody UnsubscribeRequest request) {
        EmailUnsubscribeTokens.Target target = tokens.parse(request == null ? null : request.token())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link inválido."));
        try {
            TenantContext.setCompanyId(target.companyId());
            jdbc.update("""
                    UPDATE contacts SET email_opt_out_at = COALESCE(email_opt_out_at, CURRENT_TIMESTAMP)
                     WHERE company_id = :c AND id = :id""",
                    Map.of("c", target.companyId(), "id", target.contactId()));
        } finally {
            TenantContext.clear();
        }
        return ResponseEntity.noContent().build();
    }
}
