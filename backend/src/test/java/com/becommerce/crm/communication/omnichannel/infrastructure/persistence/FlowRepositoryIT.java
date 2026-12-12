package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.dto.FlowResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowStep;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowStep.Type;
import com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository.Run;
import com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository.RunStatus;
import com.becommerce.crm.shared.RealSchemaDatabase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Fluxos no esquema real: passos em JSON, um fluxo por conversa, reserva do passo e isolamento. */
@Testcontainers
class FlowRepositoryIT {

    private UUID company;
    private UUID other;
    private UUID conversation;
    private FlowRepositoryImpl repo;
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 11, 9, 0);

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
    }

    @BeforeEach
    void data() {
        company = RealSchemaDatabase.company("Empresa A");
        other = RealSchemaDatabase.company("Empresa B");
        conversation = UUID.randomUUID();
        UUID channel = UUID.randomUUID();
        var admin = RealSchemaDatabase.admin();
        admin.update("INSERT INTO omnichannel_channels (id, company_id, type, provider, name, external_id)"
                + " VALUES (?, ?, 'WHATSAPP', 'FAKE', 'WhatsApp', ?)", channel, company, channel.toString());
        admin.update("INSERT INTO omnichannel_conversations (id, company_id, channel_id, external_phone, status,"
                + " handoff_mode, last_message_at) VALUES (?, ?, ?, '551199998888', 'OPEN', 'HUMAN', CURRENT_TIMESTAMP)",
                conversation, company, channel);
        TenantContext.setCompanyId(company);
        repo = new FlowRepositoryImpl(RealSchemaDatabase.app(), new ObjectMapper());
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    private Run run(UUID id, List<FlowStep> steps) {
        return new Run(id, conversation, "Boas-vindas", steps, true, 0, now, RunStatus.RUNNING, null, "Ana", now);
    }

    @Test
    void fluxoEExecucao_idaEVolta_umPorConversa_eReservaDoPasso() {
        List<FlowStep> steps = List.of(new FlowStep(Type.MESSAGE, "Oi", null, null, null),
                new FlowStep(Type.WAIT, null, 30, null, null), new FlowStep(Type.RESOLVE, null, null, null, null));
        UUID flowId = UUID.randomUUID();
        repo.insert(company, new FlowResponse(flowId, "Boas-vindas", true, steps));
        assertEquals(steps, repo.find(company, flowId).orElseThrow().steps());

        UUID runId = UUID.randomUUID();
        assertTrue(repo.insertRun(company, flowId, run(runId, steps)));
        assertFalse(repo.insertRun(company, flowId, run(UUID.randomUUID(), steps)), "um fluxo por vez");

        var due = RealSchemaDatabase.app().queryForList(
                "SELECT id FROM app.omnichannel_due_flow_runs(:now, 1000) WHERE id = :id",
                Map.of("now", now, "id", runId), UUID.class);
        assertEquals(List.of(runId), due);

        assertTrue(repo.claim(company, runId, 0, now));
        assertFalse(repo.claim(company, runId, 0, now), "já reservado");
        repo.advance(company, runId, 2, now.plusMinutes(30));
        Run saved = repo.findRunning(company, conversation).orElseThrow();
        assertEquals(2, saved.stepIndex());
        assertEquals(steps, saved.steps());

        // Apagar o fluxo não interrompe quem já está rodando.
        assertTrue(repo.delete(company, flowId));
        assertTrue(repo.finish(company, runId, RunStatus.DONE, null, now));
        assertFalse(repo.finish(company, runId, RunStatus.CANCELED, null, now));
        assertTrue(repo.findRunning(company, conversation).isEmpty());
        assertTrue(repo.insertRun(company, null, run(UUID.randomUUID(), steps)), "acabou: pode começar outro");
    }

    @Test
    void outraEmpresaNaoVe() {
        UUID flowId = UUID.randomUUID();
        repo.insert(company, new FlowResponse(flowId, "X", false,
                List.of(new FlowStep(Type.RETURN_TO_AI, null, null, null, null))));
        TenantContext.setCompanyId(other);
        assertTrue(repo.list(other).isEmpty());
        assertTrue(repo.find(company, flowId).isEmpty());
    }
}
