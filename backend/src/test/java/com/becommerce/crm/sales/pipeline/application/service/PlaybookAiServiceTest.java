package com.becommerce.crm.sales.pipeline.application.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlaybookAiServiceTest {

    @Test
    void separaPerguntasEPassos_eIgnoraOResto() {
        var draft = PlaybookAiService.parse("""
                Claro! Segue:
                P: Há quanto tempo percebeu a queda?
                - S: Agendar a avaliação
                p: Já fez algum tratamento?
                X: lixo
                """);
        assertEquals(List.of("Há quanto tempo percebeu a queda?", "Já fez algum tratamento?"), draft.questions());
        assertEquals(List.of("Agendar a avaliação"), draft.steps());
    }
}
