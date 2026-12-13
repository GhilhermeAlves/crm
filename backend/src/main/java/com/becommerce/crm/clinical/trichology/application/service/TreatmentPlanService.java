package com.becommerce.crm.clinical.trichology.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider.ChatMessage;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider.ChatRequest;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider.GenerationParams;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.becommerce.crm.clinical.budget.application.dto.BudgetRequest;
import com.becommerce.crm.clinical.budget.application.dto.BudgetResponse;
import com.becommerce.crm.clinical.budget.application.port.in.BudgetUseCase;
import com.becommerce.crm.clinical.procedure.application.dto.PatientProcedureRequest;
import com.becommerce.crm.clinical.procedure.application.dto.PatientProcedureResponse;
import com.becommerce.crm.clinical.procedure.application.port.in.PatientProcedureUseCase;
import com.becommerce.crm.clinical.procedure.domain.Dentition;
import com.becommerce.crm.clinical.procedure.domain.ProcedureState;
import com.becommerce.crm.clinical.trichology.application.dto.TrichologyDtos.AssessmentDetail;
import com.becommerce.crm.clinical.trichology.domain.exception.TrichologyValidationException;
import com.becommerce.crm.masterdata.contact.application.port.in.ContactUseCase;
import com.becommerce.crm.sales.recall.application.dto.CreateRecallRequest;
import com.becommerce.crm.sales.recall.application.port.in.RecallUseCase;
import com.becommerce.crm.sales.recall.domain.RecallDueUnit;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Parte 3 do fluxo: o Copiloto sugere o plano de tratamento com itens do catálogo; o profissional
 * ajusta e confirma; o plano vira procedimentos "a realizar", um orçamento em rascunho e o retorno
 * da reavaliação. A IA só escolhe itens do catálogo da clínica (validado aqui).
 */
@Service
public class TreatmentPlanService {

    static final int MAX_SESSIONS = 24;

    public record CatalogOption(UUID catalogItemId, String name, String category, long priceCents) {
    }

    public record PlanItem(UUID catalogItemId, String name, int sessions, long priceCents, String reason) {
    }

    public record PlanSuggestion(List<PlanItem> items, Integer reassessmentMonths, String notes,
                                 List<CatalogOption> catalog) {
    }

    public record ApplyItem(UUID catalogItemId, int sessions, Long priceCents) {
    }

    public record ApplyPlanRequest(List<ApplyItem> items, Integer reassessmentMonths, String title, String notes) {
    }

    public record AppliedPlan(UUID budgetId, int procedures, boolean recallCreated, String recallWarning) {
    }

    private final AssessmentService core;
    private final PatientProcedureUseCase procedures;
    private final BudgetUseCase budgets;
    private final RecallUseCase recalls;
    private final ContactUseCase contacts;
    private final ObjectProvider<AiProvider> ai;
    private final TrichologyAccess access;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public TreatmentPlanService(AssessmentService core, PatientProcedureUseCase procedures, BudgetUseCase budgets,
                                RecallUseCase recalls, ContactUseCase contacts, ObjectProvider<AiProvider> ai,
                                TrichologyAccess access, JdbcTemplate jdbc, ObjectMapper mapper) {
        this.core = core;
        this.procedures = procedures;
        this.budgets = budgets;
        this.recalls = recalls;
        this.contacts = contacts;
        this.ai = ai;
        this.access = access;
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    /** Sugestão do Copiloto (não grava nada). Sem IA, devolve só o catálogo para montar à mão. */
    public PlanSuggestion suggest(UUID companyId, UUID contactId, UUID assessmentId, UUID userId) {
        AssessmentDetail d = core.get(companyId, contactId, assessmentId);
        List<CatalogOption> catalog = inTenant(companyId, () -> catalog(companyId));
        AiProvider provider = ai.getIfAvailable();
        if (provider == null || !access.aiEnabled() || catalog.isEmpty()) {
            return new PlanSuggestion(List.of(), 6, null, catalog);
        }
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("chiefComplaint", d.chiefComplaint());
        input.put("anamnesis", d.quizAnswers() == null ? Map.of() : d.quizAnswers());
        input.put("clinicalNotes", d.clinicalNotes());
        input.put("labOpinion", d.labOpinion());
        if (d.report() != null) {
            input.put("report", d.report());
        }
        input.put("catalog", catalog.stream().map(c -> Map.of("id", c.catalogItemId().toString(), "name", c.name(),
                "category", c.category() == null ? "" : c.category())).toList());
        String system = """
                Você ajuda um profissional de tricologia a montar o plano de tratamento a partir do exame.
                Escolha SOMENTE procedimentos da lista "catalog" (use o id exatamente como está) e diga quantas
                sessões de cada um, com um motivo curto ligado aos dados do exame. Não invente procedimentos,
                não prescreva medicamentos nem doses, não afirme diagnóstico. Sugira em quantos meses reavaliar
                (3, 6, 9 ou 12). Se os dados forem insuficientes, devolva poucos itens e diga o que falta em notes.
                Português do Brasil. Responda apenas JSON:
                {"items":[{"id":"...","sessions":1,"reason":"..."}],"reassessmentMonths":6,"notes":"..."}""";
        try {
            String json = provider.chatStructured(new ChatRequest(companyId, userId, List.of(
                    new ChatMessage("system", system),
                    new ChatMessage("user", mapper.writeValueAsString(input))))
                    .withParams(new GenerationParams(access.textModel(), 0.2, 1200,
                            Duration.ofSeconds(access.timeoutSeconds())))
                    .withUsage(AiUsageSource.COPILOT, "copilot.treatment_plan", assessmentId.toString()));
            return parse(json, catalog);
        } catch (Exception e) {
            return new PlanSuggestion(List.of(), 6, "Não foi possível gerar a sugestão agora. Monte o plano manualmente.",
                    catalog);
        }
    }

    PlanSuggestion parse(String json, List<CatalogOption> catalog) throws Exception {
        Map<UUID, CatalogOption> byId = new LinkedHashMap<>();
        catalog.forEach(c -> byId.put(c.catalogItemId(), c));
        JsonNode root = mapper.readTree(json == null ? "{}" : json);
        List<PlanItem> items = new ArrayList<>();
        JsonNode arr = root.get("items");
        if (arr != null && arr.isArray()) {
            for (JsonNode n : arr) {
                UUID id;
                try {
                    id = UUID.fromString(n.path("id").asText(""));
                } catch (IllegalArgumentException e) {
                    continue;
                }
                CatalogOption c = byId.get(id);
                if (c == null || items.stream().anyMatch(i -> i.catalogItemId().equals(id))) {
                    continue;
                }
                int sessions = Math.max(1, Math.min(MAX_SESSIONS, n.path("sessions").asInt(1)));
                String reason = n.path("reason").asText(null);
                items.add(new PlanItem(id, c.name(), sessions, c.priceCents(), reason));
            }
        }
        int months = root.path("reassessmentMonths").asInt(6);
        Integer reassessment = months >= 1 && months <= 24 ? months : 6;
        String notes = root.hasNonNull("notes") ? root.get("notes").asText() : null;
        return new PlanSuggestion(items, reassessment, notes, catalog);
    }

    /** Confirma o plano: procedimentos "a realizar" (uma linha por sessão), orçamento em rascunho e retorno. */
    @Transactional
    public AppliedPlan apply(UUID companyId, UUID contactId, UUID assessmentId, ApplyPlanRequest request,
                             UUID userId, boolean canCreateFinance) {
        core.get(companyId, contactId, assessmentId);
        if (request == null || request.items() == null || request.items().isEmpty()) {
            throw new TrichologyValidationException("Inclua ao menos um procedimento no plano.");
        }
        Map<UUID, CatalogOption> byId = new LinkedHashMap<>();
        inTenant(companyId, () -> catalog(companyId)).forEach(c -> byId.put(c.catalogItemId(), c));
        List<UUID> procedureIds = new ArrayList<>();
        for (ApplyItem item : request.items()) {
            CatalogOption c = byId.get(item.catalogItemId());
            if (c == null) {
                throw new TrichologyValidationException("Procedimento fora do catálogo de serviços.");
            }
            int sessions = Math.max(1, Math.min(MAX_SESSIONS, item.sessions()));
            long price = item.priceCents() != null && item.priceCents() >= 0 ? item.priceCents() : c.priceCents();
            for (int i = 1; i <= sessions; i++) {
                PatientProcedureResponse created = procedures.create(companyId, contactId, new PatientProcedureRequest(
                        // Quem aplica o plano é o profissional do exame: fica como responsável.
                        c.catalogItemId(), ProcedureState.PLANNED, Dentition.PERMANENT, price, userId,
                        sessions > 1 ? "Plano de tratamento: sessão " + i + " de " + sessions : "Plano de tratamento",
                        null, List.of(), false, null), userId, canCreateFinance);
                procedureIds.add(created.id());
            }
        }
        String title = request.title() == null || request.title().isBlank() ? "Plano de tratamento capilar"
                : request.title().trim();
        BudgetResponse budget = budgets.create(companyId, contactId,
                new BudgetRequest(title, procedureIds, 0L, request.notes(), null), userId);
        try {
            String plan = mapper.writeValueAsString(request);
            inTenant(companyId, () -> jdbc.update("UPDATE trichology_assessments SET treatment_budget_id = ?, "
                    + "treatment_plan = CAST(? AS jsonb) WHERE company_id = ? AND id = ?",
                    budget.id(), plan, companyId, assessmentId));
        } catch (Exception e) {
            inTenant(companyId, () -> jdbc.update("UPDATE trichology_assessments SET treatment_budget_id = ? "
                    + "WHERE company_id = ? AND id = ?", budget.id(), companyId, assessmentId));
        }
        boolean recall = false;
        String warning = null;
        Integer months = request.reassessmentMonths();
        if (months != null && months > 0) {
            String phone = null;
            try {
                var contact = contacts.getById(companyId, contactId);
                phone = contact.mobile() != null && !contact.mobile().isBlank() ? contact.mobile() : contact.phone();
            } catch (RuntimeException ignored) {
                phone = null;
            }
            if (phone == null || phone.isBlank()) {
                warning = "Retorno não criado: o paciente não tem celular no cadastro.";
            } else {
                try {
                    recalls.create(companyId, new CreateRecallRequest(contactId, phone, userId, "Reavaliação tricológica",
                            months, RecallDueUnit.MONTHS, null), userId);
                    recall = true;
                } catch (RuntimeException e) {
                    warning = "Retorno não criado: " + e.getMessage();
                }
            }
        }
        return new AppliedPlan(budget.id(), procedureIds.size(), recall, warning);
    }

    private List<CatalogOption> catalog(UUID companyId) {
        return jdbc.query("SELECT id, name, category, price FROM catalog_items WHERE company_id = ? "
                // Consulta/reavaliação (opens_assessment) não entram no plano: a consulta é a que está
                // acontecendo e a reavaliação vira retorno (reassessmentMonths).
                + "AND item_type = 'SERVICE' AND active AND opens_assessment IS NOT TRUE "
                + "ORDER BY category NULLS LAST, name", (rs, n) -> {
                    BigDecimal price = rs.getBigDecimal("price");
                    return new CatalogOption(rs.getObject("id", UUID.class), rs.getString("name"),
                            rs.getString("category"), price == null ? 0L : price.movePointRight(2).longValue());
                }, companyId);
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> call) {
        UUID previous = TenantContext.getCompanyId();
        TenantContext.setCompanyId(companyId);
        try {
            return call.get();
        } finally {
            if (previous == null) {
                TenantContext.clear();
            } else {
                TenantContext.setCompanyId(previous);
            }
        }
    }
}
