package com.becommerce.crm.clinical.trichology.application.service;

import com.becommerce.crm.clinical.trichology.domain.TrichologyAssessment;
import com.becommerce.crm.clinical.trichology.domain.exception.TrichologyValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Exame do couro cabeludo (V167): inspeção estruturada, tug test e escala de classificação.
 * Fica numa coluna JSONB própria e entra no laudo como seção montada pelo sistema.
 */
@Service
public class ScalpExamService {

    /** Graus: AUSENTE, LEVE, MODERADO, INTENSO. Padrão: NAO_CICATRICIAL ou CICATRICIAL. */
    public record ScalpExam(String erythema, String scaling, String oiliness, String pattern,
                            Boolean ostiaPreserved, String tugTest, String scale, String scaleGrade,
                            String notes) {
    }

    static final Set<String> INTENSITY = Set.of("AUSENTE", "LEVE", "MODERADO", "INTENSO");
    static final Set<String> PATTERN = Set.of("NAO_CICATRICIAL", "CICATRICIAL");
    static final Set<String> TUG = Set.of("NEGATIVO", "POSITIVO");
    static final Map<String, Set<String>> SCALES = Map.of(
            "NORWOOD", Set.of("I", "II", "IIa", "III", "IIIa", "III vertex", "IV", "IVa", "V", "Va", "VI", "VII"),
            "LUDWIG", Set.of("I", "II", "III"),
            "SINCLAIR", Set.of("1", "2", "3", "4", "5"));

    private final AssessmentService core;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    @PersistenceContext
    private EntityManager entityManager;

    public ScalpExamService(AssessmentService core, JdbcTemplate jdbc, ObjectMapper mapper) {
        this.core = core;
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public ScalpExam get(UUID companyId, UUID contactId, UUID id) {
        return core.inTenant(companyId, () -> {
            core.require(companyId, contactId, id);
            return read(companyId, id).orElse(null);
        });
    }

    @Transactional
    public ScalpExam save(UUID companyId, UUID contactId, UUID id, ScalpExam exam) {
        ScalpExam clean = validate(exam);
        return core.inTenant(companyId, () -> {
            TrichologyAssessment a = core.require(companyId, contactId, id);
            a.requireEditable();
            if (entityManager != null) {
                entityManager.flush();
            }
            try {
                jdbc.update("UPDATE trichology_assessments SET scalp_exam = CAST(? AS jsonb) "
                        + "WHERE company_id = ? AND id = ?", mapper.writeValueAsString(clean), companyId, id);
            } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                throw new IllegalStateException(e);
            }
            return clean;
        });
    }

    /** Lê sem checar acesso (chamado dentro de fluxos que já checaram). */
    Optional<ScalpExam> read(UUID companyId, UUID id) {
        List<String> rows = jdbc.queryForList("SELECT scalp_exam::text FROM trichology_assessments "
                + "WHERE company_id = ? AND id = ? AND scalp_exam IS NOT NULL", String.class, companyId, id);
        if (rows.isEmpty() || rows.get(0) == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(mapper.readValue(rows.get(0), ScalpExam.class));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    static ScalpExam validate(ScalpExam e) {
        if (e == null) {
            throw new TrichologyValidationException("Informe o exame do couro cabeludo.");
        }
        check(e.erythema(), INTENSITY, "Eritema");
        check(e.scaling(), INTENSITY, "Descamação");
        check(e.oiliness(), INTENSITY, "Oleosidade");
        check(e.pattern(), PATTERN, "Padrão");
        check(e.tugTest(), TUG, "Tug test");
        String scale = blank(e.scale()) ? null : e.scale();
        String grade = blank(e.scaleGrade()) ? null : e.scaleGrade();
        if (scale != null) {
            Set<String> grades = SCALES.get(scale);
            if (grades == null) {
                throw new TrichologyValidationException("Escala inválida.");
            }
            if (grade != null && !grades.contains(grade)) {
                throw new TrichologyValidationException("Grau inválido para a escala " + scale + ".");
            }
        } else {
            grade = null;
        }
        String notes = e.notes() == null ? null : e.notes().trim();
        if (notes != null && notes.length() > 2000) {
            throw new TrichologyValidationException("Observações do couro cabeludo: até 2000 caracteres.");
        }
        return new ScalpExam(e.erythema(), e.scaling(), e.oiliness(), e.pattern(), e.ostiaPreserved(),
                e.tugTest(), scale, grade, blank(notes) ? null : notes);
    }

    private static void check(String v, Set<String> allowed, String field) {
        if (v != null && !v.isBlank() && !allowed.contains(v)) {
            throw new TrichologyValidationException(field + ": valor inválido.");
        }
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    /** Texto da seção do laudo; vazio quando nada foi preenchido. */
    static String reportText(ScalpExam e) {
        if (e == null) {
            return "";
        }
        List<String> lines = new ArrayList<>();
        add(lines, "Eritema", word(e.erythema()));
        add(lines, "Descamação", word(e.scaling()));
        add(lines, "Oleosidade", word(e.oiliness()));
        add(lines, "Padrão", "CICATRICIAL".equals(e.pattern()) ? "cicatricial"
                : "NAO_CICATRICIAL".equals(e.pattern()) ? "não cicatricial" : null);
        add(lines, "Óstios foliculares", e.ostiaPreserved() == null ? null
                : e.ostiaPreserved() ? "preservados" : "reduzidos/ausentes");
        add(lines, "Tug test", e.tugTest() == null ? null : e.tugTest().toLowerCase(java.util.Locale.ROOT));
        if (e.scale() != null) {
            String name = switch (e.scale()) {
                case "NORWOOD" -> "Norwood-Hamilton";
                case "LUDWIG" -> "Ludwig";
                default -> "Sinclair";
            };
            add(lines, "Classificação", name + (e.scaleGrade() == null ? "" : " grau " + e.scaleGrade()));
        }
        add(lines, "Observações", e.notes());
        return String.join("\n", lines);
    }

    private static String word(String v) {
        return v == null || v.isBlank() ? null : v.toLowerCase(java.util.Locale.ROOT);
    }

    private static void add(List<String> lines, String label, String value) {
        if (value != null && !value.isBlank()) {
            lines.add(label + ": " + value);
        }
    }
}
