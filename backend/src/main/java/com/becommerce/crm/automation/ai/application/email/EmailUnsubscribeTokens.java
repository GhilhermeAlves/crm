package com.becommerce.crm.automation.ai.application.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/** Link "não quero mais receber": empresa + contato assinados com HMAC (sem tabela, sem validade). */
@Component
public class EmailUnsubscribeTokens {

    public record Target(UUID companyId, UUID contactId) {
    }

    private static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DEC = Base64.getUrlDecoder();
    private static final String DEV_SECRET = "crm-dev-email-unsubscribe";

    private final byte[] secret;
    private final String baseUrl;

    public EmailUnsubscribeTokens(@Value("${app.security.secret-key:}") String secret,
                                  @Value("${app.mail.frontend-base-url:}") String baseUrl) {
        this.secret = (secret == null || secret.isBlank() ? DEV_SECRET : secret).getBytes(StandardCharsets.UTF_8);
        this.baseUrl = baseUrl == null ? "" : baseUrl.replaceAll("/+$", "");
    }

    public String token(UUID companyId, UUID contactId) {
        String payload = ENC.encodeToString((companyId + ":" + contactId).getBytes(StandardCharsets.UTF_8));
        return payload + "." + ENC.encodeToString(sign(payload));
    }

    public String link(UUID companyId, UUID contactId) {
        return baseUrl + "/descadastro?t=" + token(companyId, contactId);
    }

    public Optional<Target> parse(String token) {
        if (token == null) {
            return Optional.empty();
        }
        int dot = token.indexOf('.');
        if (dot <= 0) {
            return Optional.empty();
        }
        try {
            String payload = token.substring(0, dot);
            byte[] given = DEC.decode(token.substring(dot + 1));
            if (!MessageDigest.isEqual(given, sign(payload))) {
                return Optional.empty();
            }
            String[] ids = new String(DEC.decode(payload), StandardCharsets.UTF_8).split(":");
            return ids.length == 2
                    ? Optional.of(new Target(UUID.fromString(ids[0]), UUID.fromString(ids[1])))
                    : Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private byte[] sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(("email-unsubscribe:" + payload).getBytes(StandardCharsets.UTF_8));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException("HMAC indisponível", e);
        }
    }
}
