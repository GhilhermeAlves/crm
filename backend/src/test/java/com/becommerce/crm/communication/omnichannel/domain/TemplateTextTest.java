package com.becommerce.crm.communication.omnichannel.domain;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TemplateTextTest {

    @Test
    void camposNumeradosVemEmOrdemESemRepetir() {
        assertEquals(List.of("1", "2", "10"), TemplateText.variables("{{2}} {{10}} {{1}} {{2}}"));
        assertEquals(List.of("nome", "dia"), TemplateText.variables("Oi {{nome}}, dia {{ dia }}"));
    }

    @Test
    void preencheSemInterpretarOValor() {
        assertEquals("Oi $1 Ana, R$ 10", TemplateText.render("Oi {{1}}, {{2}}", Map.of("1", "$1 Ana", "2", "R$ 10")));
    }
}
