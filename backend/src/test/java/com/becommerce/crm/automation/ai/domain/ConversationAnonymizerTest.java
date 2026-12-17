package com.becommerce.crm.automation.ai.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConversationAnonymizerTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Meu e-mail é ana.lima@mail.com.br | Meu e-mail é [e-mail]",
        "Me liga no (34) 99999-0000 | Me liga no [número]",
        "Meu CPF é 529.982.247-25 | Meu CPF é [número]",
        "CNPJ 12.345.678/0001-90 | CNPJ [documento]",
        "Veja https://site.com/a?b=1 | Veja [link]",
        "Olá, meu nome é Carla Dias Souza e quero marcar | Olá, meu nome é [nome] e quero marcar",
        "Consulta com a Dra. Renata hoje | Consulta com a Dra. [nome] hoje",
        "Fica R$ 1.500,00 no dia 10/12/2026 às 14:30 | Fica R$ 1.500,00 no dia 10/12/2026 às 14:30"
    })
    void escondeDadosPessoaisEManteOResto(String text, String expected) {
        assertEquals(expected, ConversationAnonymizer.anonymize(text, List.of()));
    }

    @Test
    void escondeNomesConhecidosSemCortarPalavrasMaiores() {
        assertEquals("oi [nome], a [nome] falou da análise",
                ConversationAnonymizer.anonymize("oi joão, a Ana falou da análise", List.of("João da Silva", "Ana")));
    }

    @Test
    void textoVazioNaoQuebra() {
        assertEquals("", ConversationAnonymizer.anonymize(null, List.of("Ana")));
    }
}
