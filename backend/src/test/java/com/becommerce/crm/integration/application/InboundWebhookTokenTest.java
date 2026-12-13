package com.becommerce.crm.integration.application;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InboundWebhookTokenTest {

    @Test
    void tokenHas64HexCharsAndIsRandom() {
        String a = InboundWebhookService.newToken();
        assertThat(a).matches("[0-9a-f]{64}");
        assertThat(InboundWebhookService.newToken()).isNotEqualTo(a);
    }

    @Test
    void hashMatchesPostgresSha256Hex() {
        // encode(sha256(convert_to('abc','UTF8')),'hex') no Postgres
        assertThat(InboundWebhookService.sha256("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }
}
