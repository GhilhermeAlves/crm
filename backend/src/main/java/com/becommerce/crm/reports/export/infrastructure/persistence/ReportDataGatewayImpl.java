package com.becommerce.crm.reports.export.infrastructure.persistence;

import com.becommerce.crm.finance.transaction.domain.PaymentMethod;
import com.becommerce.crm.finance.transaction.domain.TransactionCategory;
import com.becommerce.crm.finance.transaction.domain.TransactionStatus;
import com.becommerce.crm.finance.transaction.domain.TransactionType;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * SELECTs nativos dos relatórios exportados. O {@code DataSource} aplica as
 * GUCs de tenant (RLS FORCE); {@code company_id} fica explícito nos filtros.
 * Datas da agenda são convertidas para o horário de Brasília.
 */
@Repository
public class ReportDataGatewayImpl implements ReportDataGateway {

    private static final RowMapper<CategoryTotalRow> CATEGORY_ROW = (rs, i) -> new CategoryTotalRow(
            TransactionCategory.valueOf(rs.getString("category")),
            rs.getLong("total_count"),
            rs.getLong("total"),
            rs.getLong("fee"),
            rs.getLong("fee_count"));

    private static final RowMapper<DailyTotalRow> DAILY_ROW = (rs, i) -> new DailyTotalRow(
            rs.getDate("day").toLocalDate(),
            TransactionType.valueOf(rs.getString("type")),
            rs.getLong("total"));

    private static final RowMapper<TransactionRow> TRANSACTION_ROW = (rs, i) -> new TransactionRow(
            rs.getDate("due_date").toLocalDate(),
            toLocalDate(rs.getDate("paid_at")),
            rs.getString("description"),
            rs.getString("contact_name"),
            TransactionCategory.valueOf(rs.getString("category")),
            PaymentMethod.valueOf(rs.getString("payment_method")),
            TransactionType.valueOf(rs.getString("type")),
            rs.getLong("amount_cents"),
            TransactionStatus.valueOf(rs.getString("status")));

    private static final RowMapper<AppointmentRow> APPOINTMENT_ROW = (rs, i) -> new AppointmentRow(
            rs.getTimestamp("start_at").toInstant(),
            rs.getString("contact_name"),
            rs.getString("type_name"),
            rs.getString("host_name"),
            rs.getString("status"),
            rs.getString("source"));

    private static final RowMapper<BudgetRow> BUDGET_ROW = (rs, i) -> new BudgetRow(
            rs.getDate("created_on").toLocalDate(),
            rs.getString("contact_name"),
            rs.getString("title"),
            rs.getString("status"),
            rs.getLong("items"),
            rs.getLong("subtotal"),
            rs.getLong("discount_cents"),
            rs.getString("payment_method") == null ? null : PaymentMethod.valueOf(rs.getString("payment_method")),
            (Integer) rs.getObject("installments"),
            toLocalDate(rs.getDate("approved_on")));

    private static final RowMapper<LeadRow> LEAD_ROW = (rs, i) -> new LeadRow(
            rs.getDate("created_on").toLocalDate(),
            rs.getString("name"),
            rs.getString("email"),
            rs.getString("phone"),
            rs.getString("source"),
            rs.getString("status"),
            rs.getString("assigned_name"),
            rs.getInt("score"));

    private static final RowMapper<ActivityRow> ACTIVITY_ROW = (rs, i) -> new ActivityRow(
            rs.getDate("activity_on").toLocalDate(),
            rs.getString("type"),
            rs.getString("subject"),
            rs.getString("contact_name"),
            rs.getString("created_by_name"));

    private static final RowMapper<TrichologyExamRow> TRICHOLOGY_EXAM_ROW = (rs, i) -> new TrichologyExamRow(
            rs.getDate("created_on").toLocalDate(),
            rs.getObject("lab_collected_on", LocalDate.class),
            rs.getString("patient_name"),
            rs.getBoolean("follow_up"),
            rs.getString("professional_name"),
            rs.getString("status"),
            rs.getString("scale"),
            rs.getString("scale_grade"),
            rs.getObject("rps", Integer.class),
            rs.getObject("plan_cents", Long.class),
            rs.getString("verification_code"),
            rs.getInt("report_version"));

    private static final RowMapper<ContactRow> CONTACT_ROW = (rs, i) -> new ContactRow(
            rs.getDate("created_on").toLocalDate(),
            rs.getString("name"),
            rs.getString("document"),
            rs.getString("email"),
            rs.getString("phone"),
            rs.getString("city"),
            rs.getString("state"),
            toLocalDate(rs.getDate("birth_date")),
            rs.getString("source"),
            rs.getString("tags"));

    /** Linhas buscadas por ida ao banco nas consultas de detalhe (até MAX_ROWS). */
    static final int DETAIL_FETCH_SIZE = 1000;

    private final NamedParameterJdbcTemplate jdbc;
    /**
     * Template próprio com {@code fetchSize} para as listas de detalhe: não altera
     * o bean compartilhado. No PostgreSQL o cursor só vale dentro de transação;
     * fora dela o driver ignora o valor sem efeito colateral.
     */
    private final NamedParameterJdbcTemplate detailJdbc;

    public ReportDataGatewayImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
        JdbcTemplate base = jdbc.getJdbcTemplate();
        JdbcTemplate detail = new JdbcTemplate(base.getDataSource());
        detail.setFetchSize(DETAIL_FETCH_SIZE);
        this.detailJdbc = new NamedParameterJdbcTemplate(detail);
    }

    @Override
    public CompanyHeader companyHeader(UUID companyId) {
        String sql = "SELECT COALESCE(NULLIF(trading_name, ''), legal_name) AS name, cnpj, logo_url "
                + "FROM companies WHERE id = :companyId";
        List<CompanyHeader> rows = jdbc.query(sql, new MapSqlParameterSource("companyId", companyId),
                (rs, i) -> new CompanyHeader(rs.getString("name"), rs.getString("cnpj"), rs.getString("logo_url")));
        return rows.isEmpty() ? new CompanyHeader("", "") : rows.get(0);
    }

    @Override
    public List<CategoryTotalRow> paidByCategory(UUID companyId, LocalDate from, LocalDate to) {
        String sql = "SELECT ft.category AS category, COUNT(*) AS total_count, "
                + "SUM(ft.amount_cents) AS total, SUM(ft.fee_cents) AS fee, "
                + "COUNT(*) FILTER (WHERE ft.fee_cents > 0) AS fee_count "
                + "FROM financial_transactions ft "
                + "WHERE ft.company_id = :companyId AND ft.status = 'PAID' "
                + "AND ft.paid_at BETWEEN :from AND :to "
                + "GROUP BY ft.category ORDER BY ft.category";
        return jdbc.query(sql, params(companyId, from, to), CATEGORY_ROW);
    }

    @Override
    public List<DailyTotalRow> paidByDay(UUID companyId, LocalDate from, LocalDate to) {
        String sql = "SELECT ft.paid_at AS day, ft.type AS type, SUM(ft.amount_cents) AS total "
                + "FROM financial_transactions ft "
                + "WHERE ft.company_id = :companyId AND ft.status = 'PAID' "
                + "AND ft.paid_at BETWEEN :from AND :to "
                + "GROUP BY ft.paid_at, ft.type ORDER BY ft.paid_at, ft.type";
        return jdbc.query(sql, params(companyId, from, to), DAILY_ROW);
    }

    @Override
    public List<TransactionRow> transactions(UUID companyId, LocalDate from, LocalDate to) {
        String sql = "SELECT ft.due_date AS due_date, ft.paid_at AS paid_at, ft.description AS description, "
                + "COALESCE(TRIM(COALESCE(c.first_name, '') || ' ' || COALESCE(c.last_name, '')), '') "
                + "AS contact_name, "
                + "ft.category AS category, ft.payment_method AS payment_method, ft.type AS type, "
                + "ft.amount_cents AS amount_cents, ft.status AS status "
                + "FROM financial_transactions ft "
                + "LEFT JOIN contacts c ON c.id = ft.contact_id AND c.deleted_at IS NULL "
                + "WHERE ft.company_id = :companyId AND ft.status <> 'CANCELLED' "
                + "AND ft.due_date BETWEEN :from AND :to "
                + "ORDER BY ft.due_date, ft.created_at, ft.id LIMIT " + (MAX_ROWS + 1);
        return detailJdbc.query(sql, params(companyId, from, to), TRANSACTION_ROW);
    }

    @Override
    public List<AppointmentRow> appointments(UUID companyId, LocalDate from, LocalDate to) {
        String sql = "SELECT a.start_at AS start_at, "
                + "COALESCE(TRIM(COALESCE(c.first_name, '') || ' ' || COALESCE(c.last_name, '')), '') "
                + "AS contact_name, "
                + "COALESCE(t.name, a.title) AS type_name, COALESCE(u.name, '') AS host_name, "
                + "a.status AS status, a.source AS source "
                + "FROM appointments a "
                + "LEFT JOIN contacts c ON c.id = a.contact_id "
                + "LEFT JOIN appointment_types t ON t.id = a.appointment_type_id "
                + "LEFT JOIN users u ON u.id = a.host_id "
                + "WHERE a.company_id = :companyId "
                + "AND (a.start_at AT TIME ZONE 'America/Sao_Paulo')::date BETWEEN :from AND :to "
                + "ORDER BY u.name, a.start_at LIMIT " + (MAX_ROWS + 1);
        return detailJdbc.query(sql, params(companyId, from, to), APPOINTMENT_ROW);
    }

    @Override
    public List<BudgetRow> budgets(UUID companyId, LocalDate from, LocalDate to) {
        // created_at/approved_at são gravados em UTC (LocalDateTime do servidor).
        String sql = "SELECT (b.created_at AT TIME ZONE 'UTC' AT TIME ZONE 'America/Sao_Paulo')::date AS created_on, "
                + "COALESCE(TRIM(COALESCE(c.first_name, '') || ' ' || COALESCE(c.last_name, '')), '') "
                + "AS contact_name, "
                + "b.title AS title, b.status AS status, "
                + "COUNT(i.id) AS items, COALESCE(SUM(i.price_cents), 0) AS subtotal, "
                + "b.discount_cents AS discount_cents, b.payment_method AS payment_method, "
                + "b.installments AS installments, "
                + "(b.approved_at AT TIME ZONE 'UTC' AT TIME ZONE 'America/Sao_Paulo')::date AS approved_on "
                + "FROM budgets b "
                + "LEFT JOIN contacts c ON c.id = b.contact_id "
                + "LEFT JOIN budget_items i ON i.budget_id = b.id "
                + "WHERE b.company_id = :companyId "
                + "AND (b.created_at AT TIME ZONE 'UTC' AT TIME ZONE 'America/Sao_Paulo')::date "
                + "BETWEEN :from AND :to "
                + "GROUP BY b.id, c.first_name, c.last_name "
                + "ORDER BY b.created_at, b.id LIMIT " + (MAX_ROWS + 1);
        return detailJdbc.query(sql, params(companyId, from, to), BUDGET_ROW);
    }

    @Override
    public List<LeadRow> leads(UUID companyId, LocalDate from, LocalDate to) {
        // Lead não tem exclusão lógica (DELETE físico); o contato sim — JOIN só com contato ativo.
        // created_at é gravado em UTC (LocalDateTime do servidor).
        String sql = "SELECT (l.created_at AT TIME ZONE 'UTC' AT TIME ZONE 'America/Sao_Paulo')::date AS created_on, "
                + "t.lab_collected_on AS lab_collected_on, "
                + "TRIM(COALESCE(c.first_name, '') || ' ' || COALESCE(c.last_name, '')) AS name, "
                + "c.email AS email, c.phone AS phone, l.source AS source, l.status AS status, "
                + "COALESCE(u.name, '') AS assigned_name, l.score AS score "
                + "FROM leads l "
                + "JOIN contacts c ON c.id = l.contact_id AND c.deleted_at IS NULL "
                + "LEFT JOIN users u ON u.id = l.assigned_to "
                + "WHERE l.company_id = :companyId "
                + "AND (l.created_at AT TIME ZONE 'UTC' AT TIME ZONE 'America/Sao_Paulo')::date "
                + "BETWEEN :from AND :to "
                + "ORDER BY l.created_at, l.id LIMIT " + (MAX_ROWS + 1);
        return detailJdbc.query(sql, params(companyId, from, to), LEAD_ROW);
    }

    @Override
    public List<ContactRow> contacts(UUID companyId, LocalDate from, LocalDate to) {
        // Só colunas em claro de contacts; o cadastro de pessoas (persons, criptografado) não entra.
        // Telefone: celular quando houver, senão o fixo. created_at é gravado em UTC.
        String sql = "SELECT (c.created_at AT TIME ZONE 'UTC' AT TIME ZONE 'America/Sao_Paulo')::date AS created_on, "
                + "TRIM(COALESCE(c.first_name, '') || ' ' || COALESCE(c.last_name, '')) AS name, "
                + "c.cpf AS document, c.email AS email, "
                + "COALESCE(NULLIF(TRIM(c.mobile), ''), c.phone) AS phone, "
                + "c.city AS city, c.state AS state, c.birth_date AS birth_date, "
                + "c.referral_source AS source, "
                + "(SELECT string_agg(t.name, ', ' ORDER BY t.name) FROM contact_tags ct "
                + "JOIN tags t ON t.id = ct.tag_id WHERE ct.contact_id = c.id) AS tags "
                + "FROM contacts c "
                + "WHERE c.company_id = :companyId AND c.deleted_at IS NULL "
                + "AND (c.created_at AT TIME ZONE 'UTC' AT TIME ZONE 'America/Sao_Paulo')::date "
                + "BETWEEN :from AND :to "
                + "ORDER BY c.created_at, c.id LIMIT " + (MAX_ROWS + 1);
        return detailJdbc.query(sql, params(companyId, from, to), CONTACT_ROW);
    }

    @Override
    public List<ActivityRow> activities(UUID companyId, LocalDate from, LocalDate to) {
        // Activity não tem exclusão lógica; contato excluído (deleted_at) sai sem nome.
        // description fica de fora de propósito (texto livre, pode ter dado clínico).
        // activity_at é LocalDateTime do servidor (UTC), como created_at.
        String sql = "SELECT (a.activity_at AT TIME ZONE 'UTC' AT TIME ZONE 'America/Sao_Paulo')::date AS activity_on, "
                + "a.type AS type, a.subject AS subject, "
                + "TRIM(COALESCE(c.first_name, '') || ' ' || COALESCE(c.last_name, '')) AS contact_name, "
                + "COALESCE(u.name, '') AS created_by_name "
                + "FROM activities a "
                + "LEFT JOIN contacts c ON c.id = a.contact_id AND c.deleted_at IS NULL "
                + "LEFT JOIN users u ON u.id = a.created_by "
                + "WHERE a.company_id = :companyId "
                + "AND (a.activity_at AT TIME ZONE 'UTC' AT TIME ZONE 'America/Sao_Paulo')::date "
                + "BETWEEN :from AND :to "
                + "ORDER BY a.activity_at, a.id LIMIT " + (MAX_ROWS + 1);
        return detailJdbc.query(sql, params(companyId, from, to), ACTIVITY_ROW);
    }

    @Override
    public List<TrichologyExamRow> trichologyExams(UUID companyId, LocalDate from, LocalDate to) {
        // created_at é TIMESTAMPTZ. Textos clínicos livres (queixa, notas, laudo) ficam de fora;
        // só escala/grau do exame do couro cabeludo e o RPS geral. Plano = total do orçamento ligado.
        String sql = "SELECT (t.created_at AT TIME ZONE 'America/Sao_Paulo')::date AS created_on, "
                + "TRIM(COALESCE(c.first_name, '') || ' ' || COALESCE(c.last_name, '')) AS patient_name, "
                + "(t.previous_assessment_id IS NOT NULL) AS follow_up, "
                + "COALESCE(u.name, '') AS professional_name, t.status AS status, "
                + "t.scalp_exam ->> 'scale' AS scale, t.scalp_exam ->> 'scaleGrade' AS scale_grade, "
                + "(t.rps_summary ->> 'overallScore')::int AS rps, "
                + "(SELECT COALESCE(SUM(i.price_cents), 0) - COALESCE(b.discount_cents, 0) "
                + "FROM budgets b LEFT JOIN budget_items i ON i.budget_id = b.id "
                + "WHERE b.id = t.treatment_budget_id GROUP BY b.id, b.discount_cents) AS plan_cents, "
                + "t.verification_code AS verification_code, t.report_version AS report_version "
                + "FROM trichology_assessments t "
                + "LEFT JOIN contacts c ON c.id = t.contact_id AND c.deleted_at IS NULL "
                + "LEFT JOIN users u ON u.id = t.professional_id "
                + "WHERE t.company_id = :companyId "
                + "AND (t.created_at AT TIME ZONE 'America/Sao_Paulo')::date BETWEEN :from AND :to "
                + "ORDER BY t.created_at, t.id LIMIT " + (MAX_ROWS + 1);
        return detailJdbc.query(sql, params(companyId, from, to), TRICHOLOGY_EXAM_ROW);
    }

    private static MapSqlParameterSource params(UUID companyId, LocalDate from, LocalDate to) {
        return new MapSqlParameterSource()
                .addValue("companyId", companyId)
                .addValue("from", from)
                .addValue("to", to);
    }

    private static LocalDate toLocalDate(Date date) {
        return date == null ? null : date.toLocalDate();
    }
}
