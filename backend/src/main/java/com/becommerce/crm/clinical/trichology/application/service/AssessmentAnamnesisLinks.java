package com.becommerce.crm.clinical.trichology.application.service;

import com.becommerce.crm.clinical.anamnesis.application.service.AnamnesisCompletionListener;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Vínculo exame tricológico ↔ anamnese ({@code trichology_assessments.anamnesis_id}, V163).
 * Ao concluir uma anamnese, exames ainda abertos do paciente sem anamnese passam a usá-la.
 */
@Component
public class AssessmentAnamnesisLinks implements AnamnesisCompletionListener {

    private final JdbcTemplate jdbc;

    @PersistenceContext
    private EntityManager entityManager;

    public AssessmentAnamnesisLinks(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** O exame recém-aberto fica pendente no Hibernate; grava antes do UPDATE por JDBC. */
    private void flush() {
        if (entityManager != null && entityManager.isJoinedToTransaction()) {
            entityManager.flush();
        }
    }

    public Optional<UUID> anamnesisOf(UUID companyId, UUID assessmentId) {
        List<UUID> ids = jdbc.queryForList("SELECT anamnesis_id FROM trichology_assessments "
                + "WHERE company_id = ? AND id = ? AND anamnesis_id IS NOT NULL", UUID.class, companyId, assessmentId);
        return ids.isEmpty() ? Optional.empty() : Optional.of(ids.get(0));
    }

    public void link(UUID companyId, UUID assessmentId, UUID anamnesisId) {
        flush();
        int updated = jdbc.update("UPDATE trichology_assessments SET anamnesis_id = ? WHERE company_id = ? AND id = ?",
                anamnesisId, companyId, assessmentId);
        if (updated == 0) {
            throw new IllegalStateException("Exame " + assessmentId + " não encontrado para ligar a anamnese.");
        }
    }

    // ------------------------------------------------------------ consulta e reavaliação (V164)

    /** Liga o exame ao agendamento que o abriu e ao exame anterior publicado (reavaliação). */
    public void linkVisit(UUID companyId, UUID assessmentId, UUID appointmentId, UUID previousAssessmentId) {
        flush();
        jdbc.update("UPDATE trichology_assessments SET appointment_id = ?, previous_assessment_id = ? "
                + "WHERE company_id = ? AND id = ?", appointmentId, previousAssessmentId, companyId, assessmentId);
    }

    /** Exame já aberto por este agendamento (não cancelado). */
    public Optional<UUID> assessmentOfAppointment(UUID companyId, UUID appointmentId) {
        List<UUID> ids = jdbc.queryForList("SELECT id FROM trichology_assessments WHERE company_id = ? "
                + "AND appointment_id = ? AND status <> 'CANCELLED' ORDER BY created_at DESC LIMIT 1",
                UUID.class, companyId, appointmentId);
        return ids.isEmpty() ? Optional.empty() : Optional.of(ids.get(0));
    }

    /** Último exame publicado do paciente (base da reavaliação). */
    public Optional<UUID> latestPublished(UUID companyId, UUID contactId) {
        List<UUID> ids = jdbc.queryForList("SELECT id FROM trichology_assessments WHERE company_id = ? "
                + "AND contact_id = ? AND status = 'PUBLISHED' ORDER BY published_at DESC NULLS LAST LIMIT 1",
                UUID.class, companyId, contactId);
        return ids.isEmpty() ? Optional.empty() : Optional.of(ids.get(0));
    }

    public record VisitInfo(UUID appointmentId, UUID previousAssessmentId, java.time.Instant previousPublishedAt) {
    }

    public Optional<VisitInfo> visitOf(UUID companyId, UUID assessmentId) {
        List<VisitInfo> rows = jdbc.query("SELECT a.appointment_id, a.previous_assessment_id, p.published_at "
                + "FROM trichology_assessments a LEFT JOIN trichology_assessments p ON p.id = a.previous_assessment_id "
                + "WHERE a.company_id = ? AND a.id = ?", (rs, n) -> new VisitInfo(
                        rs.getObject("appointment_id", UUID.class),
                        rs.getObject("previous_assessment_id", UUID.class),
                        rs.getTimestamp("published_at") == null ? null : rs.getTimestamp("published_at").toInstant()),
                companyId, assessmentId);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    // ------------------------------------------------------------ laboratório enviado (V164)

    public record LabOpinion(String text, java.time.Instant at, UUID documentId) {
    }

    public Optional<LabOpinion> labOpinion(UUID companyId, UUID assessmentId) {
        List<LabOpinion> rows = jdbc.query("SELECT lab_opinion, lab_opinion_at, lab_document_id "
                + "FROM trichology_assessments WHERE company_id = ? AND id = ?", (rs, n) -> new LabOpinion(
                        rs.getString("lab_opinion"),
                        rs.getTimestamp("lab_opinion_at") == null ? null : rs.getTimestamp("lab_opinion_at").toInstant(),
                        rs.getObject("lab_document_id", UUID.class)),
                companyId, assessmentId);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    public void saveLabDocument(UUID companyId, UUID assessmentId, UUID documentId) {
        flush();
        jdbc.update("UPDATE trichology_assessments SET lab_document_id = ? WHERE company_id = ? AND id = ?",
                documentId, companyId, assessmentId);
    }

    public record StoredExtraction(String status, String json, UUID documentId) {
    }

    public StoredExtraction labExtraction(UUID companyId, UUID assessmentId) {
        List<StoredExtraction> rows = jdbc.query("SELECT lab_extraction_status, lab_extraction::text AS j, "
                + "lab_document_id FROM trichology_assessments WHERE company_id = ? AND id = ?",
                (rs, n) -> new StoredExtraction(rs.getString("lab_extraction_status"), rs.getString("j"),
                        rs.getObject("lab_document_id", UUID.class)), companyId, assessmentId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void saveLabExtraction(UUID companyId, UUID assessmentId, String status, String json) {
        flush();
        jdbc.update("UPDATE trichology_assessments SET lab_extraction_status = ?, lab_extraction = CAST(? AS jsonb) "
                + "WHERE company_id = ? AND id = ?", status, json, companyId, assessmentId);
    }

    /** Orçamento gerado pelo plano de tratamento do exame (V166). */
    public UUID treatmentBudgetOf(UUID companyId, UUID assessmentId) {
        List<UUID> ids = jdbc.queryForList("SELECT treatment_budget_id FROM trichology_assessments "
                + "WHERE company_id = ? AND id = ? AND treatment_budget_id IS NOT NULL", UUID.class, companyId,
                assessmentId);
        return ids.isEmpty() ? null : ids.get(0);
    }

    public void saveLabOpinion(UUID companyId, UUID assessmentId, String opinion) {
        flush();
        jdbc.update("UPDATE trichology_assessments SET lab_opinion = ?, lab_opinion_at = now() "
                + "WHERE company_id = ? AND id = ?", opinion, companyId, assessmentId);
    }

    @Override
    public void onCompleted(UUID companyId, UUID contactId, UUID anamnesisId) {
        flush();
        jdbc.update("UPDATE trichology_assessments SET anamnesis_id = ? WHERE company_id = ? AND contact_id = ? "
                + "AND anamnesis_id IS NULL AND status NOT IN ('PUBLISHED', 'CANCELLED')",
                anamnesisId, companyId, contactId);
    }
}
