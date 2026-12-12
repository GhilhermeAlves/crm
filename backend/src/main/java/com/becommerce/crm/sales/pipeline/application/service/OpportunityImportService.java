package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.communication.omnichannel.application.service.ConversationContactResolver;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.masterdata.importing.application.CsvTable;
import com.becommerce.crm.sales.pipeline.application.dto.CreateOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.dto.MoveOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.port.in.OpportunityUseCase;
import com.becommerce.crm.sales.pipeline.application.port.out.StageRepository;
import com.becommerce.crm.sales.pipeline.domain.Stage;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Importa oportunidades de uma planilha CSV. Colunas (cabeçalho, sem acento ou maiúscula):
 * titulo, nome, telefone, valor (opcional), etapa (opcional; sem ela entra na primeira).
 * O contato é achado pelo telefone ou cadastrado. Cada linha é independente: erro numa não para as outras.
 */
@Service
public class OpportunityImportService {

    public static final int MAX_ROWS = 2000;

    public record Result(int created, List<String> errors) {}

    private final OpportunityUseCase opportunities;
    private final ConversationContactResolver contacts;
    private final StageRepository stages;

    public OpportunityImportService(OpportunityUseCase opportunities, ConversationContactResolver contacts,
                                    StageRepository stages) {
        this.opportunities = opportunities;
        this.contacts = contacts;
        this.stages = stages;
    }

    public Result run(UUID companyId, UUID pipelineId, String csv, UUID userId) {
        CsvTable table = CsvTable.parse(csv);
        if (table.rows().size() > MAX_ROWS) {
            return new Result(0, List.of("A planilha passa de " + MAX_ROWS + " linhas."));
        }
        List<Stage> ordered;
        try {
            TenantContext.setCompanyId(companyId);
            ordered = stages.findByPipelineIdOrdered(pipelineId);
        } finally {
            TenantContext.clear();
        }
        int created = 0;
        List<String> errors = new ArrayList<>();
        int line = 1;
        for (Map<String, String> raw : table.rows()) {
            line++;
            Map<String, String> row = normalizeKeys(raw);
            try {
                importRow(companyId, pipelineId, row, ordered, userId);
                created++;
            } catch (RuntimeException e) {
                errors.add("Linha " + line + ": " + (e.getMessage() == null ? "erro" : e.getMessage()));
            } finally {
                TenantContext.clear();
            }
        }
        return new Result(created, errors);
    }

    private void importRow(UUID companyId, UUID pipelineId, Map<String, String> row, List<Stage> ordered,
                           UUID userId) {
        String name = text(row.get("nome"));
        String phone = text(row.get("telefone"));
        String title = text(row.get("titulo"));
        if (name == null && phone == null) {
            throw new IllegalArgumentException("informe o nome ou o telefone.");
        }
        if (title == null) {
            title = name != null ? name : phone;
        }
        TenantContext.setCompanyId(companyId);
        UUID contactId = phone == null ? null : contacts.findByPhone(companyId, phone);
        if (contactId == null) {
            contactId = contacts.create(companyId, name != null ? name : phone, phone, ChannelType.WHATSAPP);
        }
        var opportunity = opportunities.create(companyId, pipelineId,
                new CreateOpportunityRequest(title, value(row.get("valor")), contactId, null, null, null), userId);
        String stageName = text(row.get("etapa"));
        if (stageName != null) {
            Stage stage = ordered.stream().filter(s -> key(s.getName()).equals(key(stageName))).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "negócio criado na primeira etapa; etapa \"" + stageName + "\" não existe."));
            if (!stage.getId().equals(opportunity.stageId())) {
                opportunities.move(companyId, opportunity.id(),
                        new MoveOpportunityRequest(null, null, stage.getId(), null, null), userId);
            }
        }
    }

    static BigDecimal value(String raw) {
        String v = text(raw);
        if (v == null) {
            return null;
        }
        v = v.replace("R$", "").replace(" ", "");
        if (v.contains(",")) {
            v = v.replace(".", "").replace(",", ".");
        }
        try {
            BigDecimal n = new BigDecimal(v);
            return n.signum() > 0 ? n : null;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("valor \"" + raw + "\" inválido.");
        }
    }

    private static Map<String, String> normalizeKeys(Map<String, String> raw) {
        Map<String, String> out = new java.util.HashMap<>();
        raw.forEach((k, v) -> out.put(key(k), v));
        return out;
    }

    static String key(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .trim().toLowerCase(Locale.ROOT);
    }

    private static String text(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
