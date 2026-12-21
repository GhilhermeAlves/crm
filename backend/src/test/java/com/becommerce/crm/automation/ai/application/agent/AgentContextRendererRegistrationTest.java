package com.becommerce.crm.automation.ai.application.agent;

import com.becommerce.crm.automation.ai.application.agent.context.PatientContext;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentContextRendererRegistrationTest {

    @Test
    void cadastroCompletoNaoMandaPedirDeNovo() {
        String line = AgentContextRenderer.registrationLine(
                new PatientContext.Registration("raquel@x.com", true, true, true));

        assertEquals("A pessoa já tem cadastro no CRM com e-mail raquel@x.com, CPF, data de nascimento, "
                + "endereço. Não peça de novo o que já está no cadastro e não diga que ela não tem cadastro.", line);
    }

    @Test
    void cadastroParcialDizOQueFaltaSemMostrarCpf() {
        String line = AgentContextRenderer.registrationLine(new PatientContext.Registration(null, true, false, false));

        assertTrue(line.contains("com CPF; ainda falta e-mail, data de nascimento, endereço"));
        assertFalse(line.matches(".*\\d{3}\\.\\d{3}.*"));
    }
}
