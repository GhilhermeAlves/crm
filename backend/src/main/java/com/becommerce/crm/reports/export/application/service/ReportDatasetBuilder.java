package com.becommerce.crm.reports.export.application.service;

import com.becommerce.crm.finance.accounting.application.service.FinanceLabels;
import com.becommerce.crm.finance.transaction.domain.TransactionCategory;
import com.becommerce.crm.finance.transaction.domain.TransactionType;
import com.becommerce.crm.reports.export.application.dto.AgendaDataset;
import com.becommerce.crm.reports.export.application.dto.AgendaDataset.ProfessionalSummary;
import com.becommerce.crm.reports.export.application.dto.BudgetsDataset;
import com.becommerce.crm.reports.export.application.dto.BudgetsDataset.StatusSummary;
import com.becommerce.crm.reports.export.application.dto.CashFlowDataset;
import com.becommerce.crm.reports.export.application.dto.CashFlowDataset.CashFlowDay;
import com.becommerce.crm.reports.export.application.dto.ActivitiesDataset;
import com.becommerce.crm.reports.export.application.dto.ActivitiesDataset.TypeCount;
import com.becommerce.crm.reports.export.application.dto.ContactsDataset;
import com.becommerce.crm.reports.export.application.dto.LeadsDataset;
import com.becommerce.crm.reports.export.application.dto.LeadsDataset.StatusCount;
import com.becommerce.crm.reports.export.application.dto.MonthlyDreDataset;
import com.becommerce.crm.reports.export.application.dto.MonthlyDreDataset.DreGroup;
import com.becommerce.crm.reports.export.application.dto.MonthlyDreDataset.DreLine;
import com.becommerce.crm.reports.export.application.dto.TransactionsDataset;
import com.becommerce.crm.reports.export.application.dto.TrichologyExamsDataset;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.TrichologyExamRow;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.AppointmentRow;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.ActivityRow;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.BudgetRow;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.CategoryTotalRow;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.DailyTotalRow;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.LeadRow;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.TransactionRow;
import com.becommerce.crm.reports.export.domain.exception.ReportExportTooLargeException;
import com.becommerce.crm.sales.activity.domain.ActivityType;
import com.becommerce.crm.sales.lead.domain.LeadStatus;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Monta os dados de cada relatório a partir do {@link ReportDataGateway}. As
 * regras (agrupamento da DRE, saldo acumulado, contagem por status) ficam em
 * métodos estáticos puros para teste sem banco.
 */
@Component
public class ReportDatasetBuilder {

    /** Grupos da DRE e as categorias de lançamento que compõem cada um. */
    private static final List<GroupSpec> DRE_GROUPS = List.of(
            new GroupSpec("Receitas", true, List.of(TransactionCategory.PROCEDURE, TransactionCategory.CONSULTATION, TransactionCategory.PRODUCT_SALE,
                    TransactionCategory.INSURANCE_TRANSFER, TransactionCategory.FINANCIAL_INCOME, TransactionCategory.OTHER_INCOME)),
            new GroupSpec("Deduções sobre receita", false, List.of(TransactionCategory.TAX_DAS, TransactionCategory.TAX_ISS, TransactionCategory.TAX_IRPJ,
                    TransactionCategory.TAX_CSLL, TransactionCategory.TAX_INSS, TransactionCategory.TAX_PIS_COFINS,
                    TransactionCategory.TAXES)),
            new GroupSpec("Despesas financeiras", false, List.of(TransactionCategory.BANK_FEES, TransactionCategory.INTEREST_FINES, TransactionCategory.CARD_FEES,
                    TransactionCategory.CREDIT_CHECK)),
            new GroupSpec("Despesas com pessoal", false, List.of(TransactionCategory.PAYROLL, TransactionCategory.PRO_LABORE, TransactionCategory.COMMISSION,
                    TransactionCategory.LABOR_CHARGES, TransactionCategory.MEAL_VOUCHER, TransactionCategory.TRANSPORT_VOUCHER,
                    TransactionCategory.THIRTEENTH_SALARY, TransactionCategory.VACATION)),
            new GroupSpec("Despesas administrativas", false, List.of(TransactionCategory.ACCOUNTING, TransactionCategory.RENT, TransactionCategory.CONDO_FEE,
                    TransactionCategory.PROPERTY_TAX, TransactionCategory.ELECTRICITY, TransactionCategory.WATER,
                    TransactionCategory.GAS, TransactionCategory.INTERNET, TransactionCategory.POSTAGE,
                    TransactionCategory.SECURITY, TransactionCategory.INSURANCE, TransactionCategory.OFFICE_SUPPLIES,
                    TransactionCategory.KITCHEN_SUPPLIES, TransactionCategory.CLEANING_SUPPLIES, TransactionCategory.EQUIPMENT,
                    TransactionCategory.PROFESSIONAL_COUNCIL, TransactionCategory.UTILITIES, TransactionCategory.OTHER_EXPENSE)),
            new GroupSpec("Divulgação e marketing", false, List.of(TransactionCategory.MARKETING)),
            new GroupSpec("Despesas clínicas", false, List.of(TransactionCategory.SUPPLIES, TransactionCategory.LAB, TransactionCategory.PROSTHETIST)));

    static final String FINANCIAL_GROUP = "Resultado financeiro";
    static final String CARD_FEES = "Taxas de cartão/maquininha";

    static final String TOO_LARGE_MESSAGE =
            "O relatório excede o limite de 50.000 linhas. Reduza o período.";

    private final ReportDataGateway gateway;

    public ReportDatasetBuilder(ReportDataGateway gateway) {
        this.gateway = gateway;
    }

    public MonthlyDreDataset monthlyDre(UUID companyId, LocalDate from, LocalDate to) {
        return dre(gateway.paidByCategory(companyId, from, to));
    }

    public CashFlowDataset cashFlow(UUID companyId, LocalDate from, LocalDate to) {
        return cashFlow(gateway.paidByDay(companyId, from, to));
    }

    public TransactionsDataset transactions(UUID companyId, LocalDate from, LocalDate to) {
        return transactions(limited(gateway.transactions(companyId, from, to)));
    }

    public AgendaDataset agenda(UUID companyId, LocalDate from, LocalDate to) {
        return agenda(limited(gateway.appointments(companyId, from, to)));
    }

    public BudgetsDataset budgets(UUID companyId, LocalDate from, LocalDate to) {
        return budgets(limited(gateway.budgets(companyId, from, to)));
    }

    public LeadsDataset leads(UUID companyId, LocalDate from, LocalDate to) {
        return leads(limited(gateway.leads(companyId, from, to)));
    }

    public ContactsDataset contacts(UUID companyId, LocalDate from, LocalDate to) {
        return new ContactsDataset(limited(gateway.contacts(companyId, from, to)));
    }

    public ActivitiesDataset activities(UUID companyId, LocalDate from, LocalDate to) {
        return activities(limited(gateway.activities(companyId, from, to)));
    }

    /** Contagem na ordem do enum ActivityType, incluindo tipos sem atividades. */
    static ActivitiesDataset activities(List<ActivityRow> rows) {
        Map<String, long[]> counts = new LinkedHashMap<>();
        for (ActivityType type : ActivityType.values()) {
            counts.put(type.name(), new long[1]);
        }
        for (ActivityRow row : rows) {
            counts.computeIfAbsent(row.type(), t -> new long[1])[0]++;
        }
        List<TypeCount> byType = new ArrayList<>();
        counts.forEach((type, c) -> byType.add(new TypeCount(type, c[0])));
        return new ActivitiesDataset(byType, rows);
    }

    /** Ordem das situações no resumo (status de trichology_assessments). */
    static final List<String> TRICHOLOGY_STATUSES = List.of("DRAFT", "QUIZ_COMPLETED", "IMAGING_IN_PROGRESS",
            "IMAGING_DONE", "CLINICAL_DONE", "EXAMS_REQUESTED", "LABS_LOADED", "AI_DRAFT_READY",
            "GUARDRAIL_BLOCKED", "REVIEWED", "PUBLISHED", "CANCELLED");

    public TrichologyExamsDataset trichologyExams(UUID companyId, LocalDate from, LocalDate to) {
        return trichologyExams(limited(gateway.trichologyExams(companyId, from, to)));
    }

    /** Contagem na ordem do fluxo; só entram as situações que aparecem no período. */
    public static TrichologyExamsDataset trichologyExams(List<TrichologyExamRow> rows) {
        Map<String, long[]> counts = new LinkedHashMap<>();
        for (String status : TRICHOLOGY_STATUSES) {
            counts.put(status, new long[1]);
        }
        for (TrichologyExamRow row : rows) {
            counts.computeIfAbsent(row.status(), s -> new long[1])[0]++;
        }
        List<TrichologyExamsDataset.StatusCount> byStatus = new ArrayList<>();
        counts.forEach((status, c) -> {
            if (c[0] > 0) {
                byStatus.add(new TrichologyExamsDataset.StatusCount(status, c[0]));
            }
        });
        return new TrichologyExamsDataset(byStatus, rows);
    }

    /** Falha a exportação quando a consulta passa de {@link ReportDataGateway#MAX_ROWS}. */
    static <T> List<T> limited(List<T> rows) {
        if (rows.size() > ReportDataGateway.MAX_ROWS) {
            throw new ReportExportTooLargeException(TOO_LARGE_MESSAGE);
        }
        return rows;
    }

    /** Resumo na ordem do fluxo do orçamento: rascunho → aprovado → perdido. */
    static BudgetsDataset budgets(List<BudgetRow> rows) {
        Map<String, long[]> totals = new LinkedHashMap<>();
        for (String status : List.of("DRAFT", "APPROVED", "LOST")) {
            totals.put(status, new long[2]);
        }
        for (BudgetRow row : rows) {
            long[] t = totals.computeIfAbsent(row.status(), s -> new long[2]);
            t[0]++;
            t[1] += row.totalCents();
        }
        List<StatusSummary> byStatus = new ArrayList<>();
        totals.forEach((status, t) -> byStatus.add(new StatusSummary(status, t[0], t[1])));
        return new BudgetsDataset(byStatus, rows);
    }

    /** Contagem na ordem do funil (LeadStatus), incluindo status sem leads. */
    static LeadsDataset leads(List<LeadRow> rows) {
        Map<String, long[]> counts = new LinkedHashMap<>();
        for (LeadStatus status : LeadStatus.values()) {
            counts.put(status.name(), new long[1]);
        }
        for (LeadRow row : rows) {
            counts.computeIfAbsent(row.status(), s -> new long[1])[0]++;
        }
        List<StatusCount> byStatus = new ArrayList<>();
        counts.forEach((status, c) -> byStatus.add(new StatusCount(status, c[0])));
        return new LeadsDataset(byStatus, rows);
    }

    static MonthlyDreDataset dre(List<CategoryTotalRow> rows) {
        Map<TransactionCategory, CategoryTotalRow> byCategory = new EnumMap<>(TransactionCategory.class);
        long feeCents = 0L;
        long feeCount = 0L;
        for (CategoryTotalRow row : rows) {
            byCategory.put(row.category(), row);
            feeCents += row.feeCents();
            feeCount += row.feeCount();
        }
        List<DreGroup> groups = new ArrayList<>();
        long result = 0L;
        for (GroupSpec spec : DRE_GROUPS) {
            List<DreLine> lines = new ArrayList<>();
            for (TransactionCategory category : spec.categories()) {
                CategoryTotalRow row = byCategory.get(category);
                lines.add(new DreLine(FinanceLabels.categoryLabel(category),
                        row == null ? 0L : row.count(), row == null ? 0L : row.totalCents()));
            }
            DreGroup group = new DreGroup(spec.label(), spec.revenue(), lines);
            result += spec.revenue() ? group.totalCents() : -group.totalCents();
            groups.add(group);
        }
        groups.add(new DreGroup(FINANCIAL_GROUP, false, List.of(new DreLine(CARD_FEES, feeCount, feeCents))));
        result -= feeCents;
        return new MonthlyDreDataset(groups, result);
    }

    static CashFlowDataset cashFlow(List<DailyTotalRow> rows) {
        Map<LocalDate, long[]> byDay = new TreeMap<>();
        for (DailyTotalRow row : rows) {
            long[] totals = byDay.computeIfAbsent(row.date(), d -> new long[2]);
            totals[row.type() == TransactionType.INCOME ? 0 : 1] += row.totalCents();
        }
        List<CashFlowDay> days = new ArrayList<>();
        long cumulative = 0L;
        long income = 0L;
        long expense = 0L;
        for (Map.Entry<LocalDate, long[]> entry : byDay.entrySet()) {
            long[] totals = entry.getValue();
            cumulative += totals[0] - totals[1];
            income += totals[0];
            expense += totals[1];
            days.add(new CashFlowDay(entry.getKey(), totals[0], totals[1], cumulative));
        }
        return new CashFlowDataset(days, income, expense);
    }

    static TransactionsDataset transactions(List<TransactionRow> rows) {
        long income = 0L;
        long expense = 0L;
        for (TransactionRow row : rows) {
            if (row.type() == TransactionType.INCOME) {
                income += row.amountCents();
            } else {
                expense += row.amountCents();
            }
        }
        return new TransactionsDataset(rows, income, expense);
    }

    static AgendaDataset agenda(List<AppointmentRow> rows) {
        Map<String, long[]> byHost = new LinkedHashMap<>();
        for (AppointmentRow row : rows) {
            String host = row.hostName() == null || row.hostName().isBlank() ? "Sem profissional" : row.hostName();
            long[] counts = byHost.computeIfAbsent(host, h -> new long[5]);
            switch (row.status()) {
                case "SCHEDULED" -> counts[0]++;
                case "CONFIRMED" -> counts[1]++;
                case "COMPLETED" -> counts[2]++;
                case "NO_SHOW" -> counts[3]++;
                case "CANCELED" -> counts[4]++;
                default -> { }
            }
        }
        List<ProfessionalSummary> professionals = new ArrayList<>();
        byHost.forEach((name, c) -> professionals.add(new ProfessionalSummary(name, c[0], c[1], c[2], c[3], c[4])));
        return new AgendaDataset(professionals, rows);
    }

    private record GroupSpec(String label, boolean revenue, List<TransactionCategory> categories) {}
}
