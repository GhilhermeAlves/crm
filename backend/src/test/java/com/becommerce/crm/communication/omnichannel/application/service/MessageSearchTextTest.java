package com.becommerce.crm.communication.omnichannel.application.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessageSearchTextTest {

    @Test
    void separaPalavrasEFrases() {
        assertEquals(new MessageSearchText("orçamento pronto", List.of("limpeza de pele")),
                MessageSearchText.parse(" orçamento  \"limpeza  de pele\" pronto "));
        assertEquals(new MessageSearchText("", List.of("bom dia")), MessageSearchText.parse("“bom dia”"));
    }

    @Test
    void aspaSemFechar_viraPalavra() {
        assertEquals(new MessageSearchText("bom dia", List.of()), MessageSearchText.parse("\"bom dia"));
    }

    @Test
    void textoCurtoOuVazio_naoBusca() {
        assertTrue(MessageSearchText.parse(null).isTooShort());
        assertTrue(MessageSearchText.parse("\"\" a").isTooShort());
    }
}
