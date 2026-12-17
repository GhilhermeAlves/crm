package com.becommerce.crm.masterdata.company.application.service;

import com.becommerce.crm.automation.workflow.application.service.WorkflowTemplateSeeder;
import com.becommerce.crm.sales.scheduling.application.service.SchedulingTemplateSeeder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Ponto de partida de uma especialidade em que a empresa entra pela primeira vez (V210): funil,
 * tipo de consulta e automações. Idempotente: ao voltar a uma especialidade já usada, nada é criado.
 * Os modelos de anamnese e de documentos nascem sozinhos na primeira consulta de cada tela.
 */
@Component
public class SegmentStarterSeeder {

    private static final String[] STAGES = {
        "Novo Lead", "Avaliação Agendada", "Orçamento Enviado", "Negociação", "Tratamento Fechado"};
    private static final int[] PROBABILITIES = {10, 25, 50, 75, 90};

    private final JdbcTemplate jdbc;
    private final WorkflowTemplateSeeder workflows;
    private final SchedulingTemplateSeeder scheduling;

    public SegmentStarterSeeder(JdbcTemplate jdbc, WorkflowTemplateSeeder workflows,
                                SchedulingTemplateSeeder scheduling) {
        this.jdbc = jdbc;
        this.workflows = workflows;
        this.scheduling = scheduling;
    }

    /** Deve rodar com o TenantContext da empresa e a especialidade nova já gravada. */
    public void seed(UUID companyId) {
        workflows.seedTemplates(companyId);
        seedPipeline(companyId);
        List<UUID> hosts = jdbc.queryForList("SELECT user_id FROM memberships WHERE company_id = ? "
                + "AND status = 'ACTIVE' ORDER BY (role = 'OWNER') DESC, created_at LIMIT 1", UUID.class, companyId);
        if (!hosts.isEmpty()) {
            scheduling.seedDefaults(companyId, hosts.get(0));
        }
    }

    private void seedPipeline(UUID companyId) {
        Integer existing = jdbc.queryForObject(
                "SELECT COUNT(*) FROM pipelines WHERE company_id = ?", Integer.class, companyId);
        if (existing != null && existing > 0) {
            return;
        }
        UUID pipelineId = UUID.randomUUID();
        jdbc.update("INSERT INTO pipelines (id, company_id, name) VALUES (?, ?, 'Funil comercial')",
                pipelineId, companyId);
        for (int i = 0; i < STAGES.length; i++) {
            jdbc.update("INSERT INTO stages (id, pipeline_id, company_id, name, \"order\", probability) "
                            + "VALUES (?, ?, ?, ?, ?, ?)",
                    UUID.randomUUID(), pipelineId, companyId, STAGES[i], i + 1, PROBABILITIES[i]);
        }
    }
}
