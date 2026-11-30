package com.becommerce.crm.reports.export.application.service.render;

import com.becommerce.crm.finance.accounting.application.service.FinanceLabels;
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
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.AppointmentRow;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.BudgetRow;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.CompanyHeader;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.ActivityRow;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.ContactRow;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.LeadRow;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.TransactionRow;
import com.becommerce.crm.reports.export.application.service.render.ReportDocument.Column;
import com.becommerce.crm.reports.export.application.service.render.ReportDocument.Money;
import com.becommerce.crm.reports.export.application.service.render.ReportDocument.ReportTable;
import com.becommerce.crm.reports.export.application.service.render.ReportDocument.Row;
import com.becommerce.crm.reports.export.domain.ReportExportType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Converte o dataset de cada tipo em um {@link ReportDocument} — o layout de
 * cada relatório é descrito uma vez aqui e reaproveitado pelo PDF e pelo Excel.
 */
public final class ReportDocumentFactory {

    public static final String RESULT_LABEL = "Resultado do mês";

    private static final ZoneId CLINIC_ZONE = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private ReportDocumentFactory() {
    }

    public static ReportDocument monthlyDre(MonthlyDreDataset data, YearMonth month, CompanyHeader company,
                                            LocalDateTime issuedAt) {
        List<Row> rows = new ArrayList<>();
        for (DreGroup group : data.groups()) {
            rows.add(Row.group(group.label()));
            for (DreLine line : group.lines()) {
                rows.add(Row.item(line.label(), line.count(), new Money(signed(group, line.totalCents()))));
            }
            rows.add(Row.subtotal("Total " + lowerFirst(group.label()), group.count(),
                    new Money(signed(group, group.totalCents()))));
        }
        rows.add(Row.total(RESULT_LABEL, null, new Money(data.resultCents())));
        ReportTable table = new ReportTable(null, List.of(
                Column.text("Conta", 4f), Column.count("Lançamentos"), Column.money("Valor")), rows);
        return new ReportDocument(ReportExportType.MONTHLY_DRE.label() + " — regime de caixa",
                FinanceLabels.monthLabel(month), company.name(), company.cnpj(), issuedAt, false, List.of(table));
    }

    public static ReportDocument cashFlow(CashFlowDataset data, LocalDate from, LocalDate to,
                                          CompanyHeader company, LocalDateTime issuedAt) {
        List<Row> rows = new ArrayList<>();
        for (CashFlowDay day : data.days()) {
            rows.add(Row.item(day.date(), new Money(day.incomeCents()), new Money(-day.expenseCents()),
                    new Money(day.balanceCents()), new Money(day.cumulativeCents())));
        }
        rows.add(Row.total("Total do período", new Money(data.incomeCents()), new Money(-data.expenseCents()),
                new Money(data.balanceCents()), new Money(data.balanceCents())));
        ReportTable table = new ReportTable(null, List.of(Column.date("Data"), Column.money("Entradas"),
                Column.money("Saídas"), Column.money("Saldo do dia"), Column.money("Saldo acumulado")), rows);
        return new ReportDocument(ReportExportType.CASH_FLOW.label() + " — realizado", range(from, to),
                company.name(), company.cnpj(), issuedAt, false, List.of(table));
    }

    public static ReportDocument transactions(TransactionsDataset data, LocalDate from, LocalDate to,
                                              CompanyHeader company, LocalDateTime issuedAt) {
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        List<Row> rows = new ArrayList<>();
        for (TransactionRow row : data.rows()) {
            long signedCents = row.type() == TransactionType.EXPENSE ? -row.amountCents() : row.amountCents();
            boolean overdue = row.dueDate().isBefore(today);
            rows.add(Row.item(row.dueDate(), row.paidAt(), row.description(), blank(row.contactName()),
                    FinanceLabels.categoryLabel(row.category()), FinanceLabels.paymentLabel(row.paymentMethod()),
                    row.type() == TransactionType.INCOME ? "Receita" : "Despesa", new Money(signedCents),
                    FinanceLabels.statusLabel(row.status(), overdue)));
        }
        rows.add(Row.subtotal("Total de receitas", null, null, null, null, null, null,
                new Money(data.incomeCents()), null));
        rows.add(Row.subtotal("Total de despesas", null, null, null, null, null, null,
                new Money(-data.expenseCents()), null));
        rows.add(Row.total("Saldo do período", null, null, null, null, null, null,
                new Money(data.balanceCents()), null));
        ReportTable table = new ReportTable(null, List.of(Column.date("Vencimento"), Column.date("Pagamento"),
                Column.text("Descrição", 3f), Column.text("Paciente", 2f), Column.text("Categoria", 1.6f),
                Column.text("Forma de pagamento", 1.5f), Column.text("Tipo", 0.9f), Column.money("Valor"),
                Column.text("Status", 1f)), rows);
        return new ReportDocument(ReportExportType.TRANSACTIONS.label(), range(from, to), company.name(),
                company.cnpj(), issuedAt, true, List.of(table));
    }

    public static ReportDocument agenda(AgendaDataset data, LocalDate from, LocalDate to, CompanyHeader company,
                                        LocalDateTime issuedAt) {
        List<Row> summaryRows = new ArrayList<>();
        long[] totals = new long[6];
        for (ProfessionalSummary p : data.professionals()) {
            summaryRows.add(Row.item(p.name(), p.scheduled(), p.confirmed(), p.completed(), p.noShow(),
                    p.canceled(), p.total()));
            totals[0] += p.scheduled();
            totals[1] += p.confirmed();
            totals[2] += p.completed();
            totals[3] += p.noShow();
            totals[4] += p.canceled();
            totals[5] += p.total();
        }
        summaryRows.add(Row.total("Total", totals[0], totals[1], totals[2], totals[3], totals[4], totals[5]));
        ReportTable summary = new ReportTable("Resumo por profissional", List.of(Column.text("Profissional", 3f),
                Column.count("Agendadas"), Column.count("Confirmadas"), Column.count("Realizadas"),
                Column.count("Faltas"), Column.count("Canceladas"), Column.count("Total")), summaryRows);

        List<Row> detailRows = new ArrayList<>();
        for (AppointmentRow row : data.rows()) {
            detailRows.add(Row.item(DATE_TIME.format(row.startAt().atZone(CLINIC_ZONE)),
                    blank(row.contactName()), blank(row.typeName()), blank(row.hostName()),
                    statusLabel(row.status()), sourceLabel(row.source())));
        }
        ReportTable detail = new ReportTable("Consultas", List.of(Column.text("Data e hora", 1.4f),
                Column.text("Paciente", 2.4f), Column.text("Tipo", 2f), Column.text("Profissional", 2f),
                Column.text("Status", 1.2f), Column.text("Origem", 1.1f)), detailRows);
        return new ReportDocument(ReportExportType.AGENDA.label(), range(from, to), company.name(),
                company.cnpj(), issuedAt, true, List.of(summary, detail));
    }

    public static ReportDocument budgets(BudgetsDataset data, LocalDate from, LocalDate to, CompanyHeader company,
                                         LocalDateTime issuedAt) {
        List<Row> summaryRows = new ArrayList<>();
        for (StatusSummary s : data.byStatus()) {
            summaryRows.add(Row.item(budgetStatusLabel(s.status()), s.count(), new Money(s.totalCents())));
        }
        summaryRows.add(Row.total("Total", data.count(), new Money(data.totalCents())));
        ReportTable summary = new ReportTable("Resumo por situação", List.of(Column.text("Situação", 3f),
                Column.count("Orçamentos"), Column.money("Valor total")), summaryRows);

        List<Row> detailRows = new ArrayList<>();
        for (BudgetRow row : data.rows()) {
            detailRows.add(Row.item(row.createdOn(), blank(row.contactName()), blank(row.title()),
                    budgetStatusLabel(row.status()), row.items(), new Money(row.subtotalCents()),
                    new Money(-row.discountCents()), new Money(row.totalCents()), paymentLabel(row),
                    row.approvedOn()));
        }
        detailRows.add(Row.total("Total", null, null, null, null, null, null,
                new Money(data.totalCents()), null, null));
        ReportTable detail = new ReportTable("Orçamentos", List.of(Column.date("Data"),
                Column.date("Exame de sangue"), Column.text("Intervalo", 1.2f),
                Column.text("Paciente", 2.4f), Column.text("Orçamento", 2.2f), Column.text("Situação", 1.1f),
                Column.count("Itens"), Column.money("Subtotal"), Column.money("Desconto"), Column.money("Total"),
                Column.text("Pagamento", 2.2f), Column.date("Aprovado em")), detailRows);
        return new ReportDocument(ReportExportType.BUDGETS.label(), range(from, to), company.name(),
                company.cnpj(), issuedAt, true, List.of(summary, detail));
    }

    public static ReportDocument leads(LeadsDataset data, LocalDate from, LocalDate to, CompanyHeader company,
                                       LocalDateTime issuedAt) {
        List<Row> summaryRows = new ArrayList<>();
        for (StatusCount s : data.byStatus()) {
            summaryRows.add(Row.item(leadStatusLabel(s.status()), s.count()));
        }
        summaryRows.add(Row.total("Total", data.count()));
        ReportTable summary = new ReportTable("Resumo por status", List.of(Column.text("Status", 3f),
                Column.count("Leads")), summaryRows);

        List<Row> detailRows = new ArrayList<>();
        for (LeadRow row : data.rows()) {
            detailRows.add(Row.item(row.createdOn(), blank(row.name()), row.email(), row.phone(),
                    leadSourceLabel(row.source()), leadStatusLabel(row.status()), blank(row.assignedName()),
                    (long) row.score()));
        }
        ReportTable detail = new ReportTable("Leads", List.of(Column.date("Criado em"),
                Column.text("Nome", 2.4f),
                Column.personal("E-mail", 2.2f, ReportFieldMasker.SensitiveField.EMAIL),
                Column.personal("Telefone", 1.4f, ReportFieldMasker.SensitiveField.PHONE),
                Column.text("Origem", 1.1f), Column.text("Status", 1.2f), Column.text("Responsável", 1.8f),
                Column.count("Score")), detailRows);
        return new ReportDocument(ReportExportType.LEADS.label(), range(from, to), company.name(),
                company.cnpj(), issuedAt, true, List.of(summary, detail));
    }

    public static ReportDocument contacts(ContactsDataset data, LocalDate from, LocalDate to,
                                          CompanyHeader company, LocalDateTime issuedAt) {
        List<Row> rows = new ArrayList<>();
        for (ContactRow row : data.rows()) {
            rows.add(Row.item(row.createdOn(), blank(row.name()), row.document(), row.email(), row.phone(),
                    cityState(row.city(), row.state()), row.birthDate(), blank(row.source()), blank(row.tags())));
        }
        // Total geral no rodapé; células sem valor ficam vazias (a máscara ignora texto em branco).
        rows.add(Row.total("Total", data.count() + (data.count() == 1 ? " contato" : " contatos"),
                "", "", "", "", "", "", ""));
        ReportTable detail = new ReportTable("Contatos", List.of(Column.date("Cadastrado em"),
                Column.text("Nome", 2.2f),
                Column.personal("Documento", 1.4f, ReportFieldMasker.SensitiveField.CPF),
                Column.personal("E-mail", 2.0f, ReportFieldMasker.SensitiveField.EMAIL),
                Column.personal("Telefone", 1.3f, ReportFieldMasker.SensitiveField.PHONE),
                Column.text("Cidade/UF", 1.4f),
                new Column("Nascimento", ReportDocument.ColumnKind.DATE, 1.1f,
                        ReportFieldMasker.SensitiveField.BIRTH_DATE),
                Column.text("Origem", 1.2f), Column.text("Tags", 1.6f)), rows);
        return new ReportDocument(ReportExportType.CONTACTS.label(), range(from, to), company.name(),
                company.cnpj(), issuedAt, true, List.of(detail));
    }

    /** "Campinas/SP", só a cidade ou só a UF; "—" quando não há nenhuma. */
    static String cityState(String city, String state) {
        String c = city == null ? "" : city.trim();
        String s = state == null ? "" : state.trim();
        if (!c.isEmpty() && !s.isEmpty()) {
            return c + "/" + s;
        }
        return blank(c.isEmpty() ? s : c);
    }

    public static ReportDocument activities(ActivitiesDataset data, LocalDate from, LocalDate to,
                                            CompanyHeader company, LocalDateTime issuedAt) {
        List<Row> summaryRows = new ArrayList<>();
        for (TypeCount t : data.byType()) {
            summaryRows.add(Row.item(activityTypeLabel(t.type()), t.count()));
        }
        summaryRows.add(Row.total("Total", data.count()));
        ReportTable summary = new ReportTable("Resumo por tipo", List.of(Column.text("Tipo", 3f),
                Column.count("Atividades")), summaryRows);

        List<Row> detailRows = new ArrayList<>();
        for (ActivityRow row : data.rows()) {
            detailRows.add(Row.item(row.activityOn(), activityTypeLabel(row.type()), blank(row.subject()),
                    blank(row.contactName()), blank(row.createdByName())));
        }
        ReportTable detail = new ReportTable("Atividades", List.of(Column.date("Data"),
                Column.text("Tipo", 1.2f), Column.text("Assunto", 3f), Column.text("Contato", 2.2f),
                Column.text("Registrado por", 1.8f)), detailRows);
        return new ReportDocument(ReportExportType.ACTIVITIES.label(), range(from, to), company.name(),
                company.cnpj(), issuedAt, true, List.of(summary, detail));
    }

    public static ReportDocument trichologyExams(TrichologyExamsDataset data, LocalDate from, LocalDate to,
                                                 CompanyHeader company, LocalDateTime issuedAt) {
        List<Row> summaryRows = new ArrayList<>();
        for (TrichologyExamsDataset.StatusCount s : data.byStatus()) {
            summaryRows.add(Row.item(trichologyStatusLabel(s.status()), s.count()));
        }
        summaryRows.add(Row.total("Total", data.count()));
        ReportTable summary = new ReportTable("Resumo por situação", List.of(Column.text("Situação", 3f),
                Column.count("Exames")), summaryRows);

        List<Row> detailRows = new ArrayList<>();
        long planTotal = 0;
        for (TrichologyExamRow row : data.rows()) {
            if (row.planCents() != null) {
                planTotal += row.planCents();
            }
            detailRows.add(Row.item(row.createdOn(), row.labCollectedOn(),
                    labInterval(row.createdOn(), row.labCollectedOn()), blank(row.patientName()),
                    row.followUp() ? "Retorno" : "Primeira avaliação", blank(row.professionalName()),
                    trichologyStatusLabel(row.status()), classification(row.scale(), row.scaleGrade()),
                    row.rps() == null ? NO_VALUE : row.rps().toString(),
                    row.planCents() == null ? null : new Money(row.planCents()), reportCode(row)));
        }
        detailRows.add(Row.total("Total", null, null, null, null, null, null, null, null, new Money(planTotal), null));
        ReportTable detail = new ReportTable("Exames", List.of(Column.date("Data"),
                Column.text("Paciente", 2.4f), Column.text("Tipo", 1.4f), Column.text("Profissional", 1.8f),
                Column.text("Situação", 1.4f),
                Column.personal("Classificação", 1.4f, ReportFieldMasker.SensitiveField.CLINICAL),
                Column.personal("RPS", 0.7f, ReportFieldMasker.SensitiveField.CLINICAL),
                Column.money("Plano"), Column.text("Laudo", 1.3f)), detailRows);
        return new ReportDocument(ReportExportType.TRICHOLOGY_EXAMS.label(), range(from, to), company.name(),
                company.cnpj(), issuedAt, true, List.of(summary, detail));
    }

    private static final String NO_VALUE = ReportFieldMasker.OMITTED;

    /** Tempo entre a coleta do exame de sangue e o exame na clínica, para comparar resultados. */
    static String labInterval(LocalDate examOn, LocalDate labOn) {
        if (examOn == null || labOn == null) {
            return "";
        }
        long days = java.time.temporal.ChronoUnit.DAYS.between(labOn, examOn);
        if (days == 0) {
            return "mesmo dia";
        }
        long abs = Math.abs(days);
        return abs + (abs == 1 ? " dia " : " dias ") + (days > 0 ? "antes" : "depois");
    }

    static String classification(String scale, String grade) {
        if (scale == null || scale.isBlank()) {
            return NO_VALUE;
        }
        String name = switch (scale) {
            case "NORWOOD" -> "Norwood";
            case "LUDWIG" -> "Ludwig";
            case "SINCLAIR" -> "Sinclair";
            default -> scale;
        };
        return grade == null || grade.isBlank() ? name : name + " " + grade;
    }

    /** Código de verificação com a versão (v2 em diante); sem laudo publicado, "—". */
    static String reportCode(TrichologyExamRow row) {
        if (row.verificationCode() == null || row.verificationCode().isBlank()) {
            return NO_VALUE;
        }
        return row.reportVersion() > 1 ? row.verificationCode() + " (v" + row.reportVersion() + ")"
                : row.verificationCode();
    }

    static String trichologyStatusLabel(String status) {
        return switch (status) {
            case "DRAFT" -> "Rascunho";
            case "QUIZ_COMPLETED" -> "Questionário respondido";
            case "IMAGING_IN_PROGRESS" -> "Fotos em andamento";
            case "IMAGING_DONE" -> "Fotos concluídas";
            case "CLINICAL_DONE" -> "Exame clínico feito";
            case "EXAMS_REQUESTED" -> "Exames solicitados";
            case "LABS_LOADED" -> "Exames lançados";
            case "AI_DRAFT_READY" -> "Rascunho do laudo";
            case "GUARDRAIL_BLOCKED" -> "Laudo bloqueado";
            case "REVIEWED" -> "Laudo revisado";
            case "PUBLISHED" -> "Laudo publicado";
            case "CANCELLED" -> "Cancelado";
            default -> status;
        };
    }

    static String activityTypeLabel(String type) {
        return switch (type) {
            case "CALL" -> "Ligação";
            case "MEETING" -> "Reunião";
            case "EMAIL" -> "E-mail";
            case "MESSAGE" -> "Mensagem";
            case "NOTE" -> "Anotação";
            case "PROPOSAL" -> "Proposta";
            case "FOLLOW_UP" -> "Follow-up";
            case "OTHER" -> "Outro";
            default -> type;
        };
    }

    static String leadStatusLabel(String status) {
        return switch (status) {
            case "NEW" -> "Novo";
            case "CONTACTED" -> "Contatado";
            case "QUALIFIED" -> "Qualificado";
            case "UNQUALIFIED" -> "Desqualificado";
            case "CONVERTED" -> "Convertido";
            case "LOST" -> "Perdido";
            default -> status;
        };
    }

    static String leadSourceLabel(String source) {
        return switch (source) {
            case "WHATSAPP" -> "WhatsApp";
            case "INSTAGRAM" -> "Instagram";
            case "FORM" -> "Formulário";
            case "API" -> "API";
            case "IMPORT" -> "Importação";
            case "MANUAL" -> "Manual";
            default -> source;
        };
    }

    static String budgetStatusLabel(String status) {
        return switch (status) {
            case "DRAFT" -> "Em aberto";
            case "APPROVED" -> "Aprovado";
            case "LOST" -> "Perdido";
            default -> status;
        };
    }

    /** "PIX", "Cartão de crédito em 3x" ou "—" para orçamento ainda não aprovado. */
    private static String paymentLabel(BudgetRow row) {
        if (row.paymentMethod() == null) {
            return "—";
        }
        String method = FinanceLabels.paymentLabel(row.paymentMethod());
        return row.installments() != null && row.installments() > 1
                ? method + " em " + row.installments() + "x"
                : method;
    }

    static String statusLabel(String status) {
        return switch (status) {
            case "SCHEDULED" -> "Agendada";
            case "CONFIRMED" -> "Confirmada";
            case "COMPLETED" -> "Realizada";
            case "NO_SHOW" -> "Falta";
            case "CANCELED" -> "Cancelada";
            default -> status;
        };
    }

    static String sourceLabel(String source) {
        return switch (source) {
            case "INTERNAL" -> "CRM";
            case "PUBLIC_LINK" -> "Link público";
            case "WHATSAPP" -> "WhatsApp";
            default -> source;
        };
    }

    private static long signed(DreGroup group, long cents) {
        return group.revenue() ? cents : -cents;
    }

    private static String range(LocalDate from, LocalDate to) {
        return FinanceLabels.dateLabel(from) + " a " + FinanceLabels.dateLabel(to);
    }

    private static String lowerFirst(String text) {
        return Character.toLowerCase(text.charAt(0)) + text.substring(1);
    }

    private static String blank(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}
