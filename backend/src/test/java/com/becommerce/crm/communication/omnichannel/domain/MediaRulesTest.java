package com.becommerce.crm.communication.omnichannel.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MediaRulesTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G'};

    private static byte[] ascii(String text) {
        return text.getBytes(StandardCharsets.ISO_8859_1);
    }

    @ParameterizedTest
    @CsvSource({"%PDF-1.7, a.pdf, application/pdf", "OggS..., a.ogg, audio/ogg", "ID3..., a.mp3, audio/mpeg",
            "....ftypM4A x, a.m4a, audio/mp4", "....ftypisom, a.mp4, video/mp4", "ola, a.txt, text/plain"})
    void descobreOTipoPeloConteudo(String content, String name, String expected) {
        assertEquals(expected, MediaRules.requireSendable(ascii(content), name));
    }

    @Test
    void nomeDeImagemComOutroConteudo_recusa() {
        assertThrows(OmnichannelValidationException.class,
                () -> MediaRules.requireSendable(ascii("<html><script>"), "foto.png"));
        assertThrows(OmnichannelValidationException.class,
                () -> MediaRules.requireSendable(ascii("....ftypqt  "), "video.mov"));
        assertThrows(OmnichannelValidationException.class, () -> MediaRules.requireSendable(new byte[0], "a.pdf"));
    }

    @Test
    void imagemTemLimiteMenorQueOsDemais() {
        byte[] big = Arrays.copyOf(PNG, MediaRules.IMAGE_MAX_BYTES + 1);
        assertThrows(OmnichannelValidationException.class, () -> MediaRules.requireSendable(big, "a.png"));
        byte[] pdf = Arrays.copyOf(ascii("%PDF-"), MediaRules.IMAGE_MAX_BYTES + 1);
        assertEquals("application/pdf", MediaRules.requireSendable(pdf, "a.pdf"));
    }

    @Test
    void soAbreNaTelaTipoConhecido() {
        assertTrue(MediaRules.canShowInline("audio/ogg; codecs=opus"));
        assertFalse(MediaRules.canShowInline("text/html"));
        assertFalse(MediaRules.canShowInline("image/svg+xml"));
        assertFalse(MediaRules.canShowInline(null));
    }
}
