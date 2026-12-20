package com.becommerce.crm.automation.ai.application.email;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class EmailUnsubscribeTokensTest {
    private final EmailUnsubscribeTokens tokens = new EmailUnsubscribeTokens("segredo-teste", "https://app.test");

    @Test
    void roundTrip() {
        UUID c = UUID.randomUUID(), p = UUID.randomUUID();
        String t = tokens.token(c, p);
        assertThat(tokens.parse(t)).contains(new EmailUnsubscribeTokens.Target(c, p));
        assertThat(tokens.link(c, p)).isEqualTo("https://app.test/descadastro?t=" + t);
    }

    @Test
    void rejectsTamperedOrGarbage() {
        String t = tokens.token(UUID.randomUUID(), UUID.randomUUID());
        assertThat(tokens.parse(t.substring(0, t.length() - 2) + "xx")).isEmpty();
        assertThat(tokens.parse("lixo")).isEmpty();
        assertThat(tokens.parse(null)).isEmpty();
    }

    @Test
    void otherSecretDoesNotValidate() {
        String t = tokens.token(UUID.randomUUID(), UUID.randomUUID());
        assertThat(new EmailUnsubscribeTokens("outro", "https://app.test").parse(t)).isEmpty();
    }
}
