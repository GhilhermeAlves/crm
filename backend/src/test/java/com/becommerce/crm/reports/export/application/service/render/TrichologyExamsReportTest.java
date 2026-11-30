package com.becommerce.crm.reports.export.application.service.render;

import com.becommerce.crm.reports.export.application.dto.TrichologyExamsDataset;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.CompanyHeader;
import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.TrichologyExamRow;
import com.becommerce.crm.reports.export.application.service.ReportDatasetBuilder;
import com.becommerce.crm.reports.export.application.service.render.ReportDocument.Money;
import com.becommerce.crm.reports.export.application.service.render.ReportDocument.ReportTable;
import com.becommerce.crm.reports.export.application.service.render.ReportDocument.Row;
import com.becommerce.crm.reports.export.domain.ReportExportType;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Relatório de exames tricológicos: resumo por situação, rótulos e máscara dos dados clínicos. */
class TrichologyExamsReportTest {

    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 30);

    private static TrichologyExamsDataset dataset() {
        return ReportDatasetBuilder.trichologyExams(List.of(
                new TrichologyExamRow(FROM, FROM.minusDays(12), "Ana Souza", false, "Paulo", "PUBLISHED", "LUDWIG", "II", 62,
                        150_000L, "T73YABCD", 1),
                new TrichologyExamRow(FROM.plusDays(3), null, "Ana Souza", true, "Paulo", "PUBLISHED", "LUDWIG", "II",
                        70, null, "K2PQWXYZ", 2),
                new TrichologyExamRow(FROM.plusDays(5), null, "", false, "", "DRAFT", null, null, null, null, null, 1)));
    }

    private static ReportDocument document() {
        return ReportDocumentFactory.trichologyExams(dataset(), FROM, TO,
                new CompanyHeader("Clínica", "00.000.000/0001-00"), LocalDateTime.of(2026, 12, 1, 9, 0));
    }

    @Test
    void summaryFollowsFlowOrderAndSkipsEmptyStatuses() {
        TrichologyExamsDataset data = dataset();

        assertThat(data.count()).isEqualTo(3);
        assertThat(data.byStatus()).extracting(TrichologyExamsDataset.StatusCount::status)
                .containsExactly("DRAFT", "PUBLISHED");
        assertThat(data.byStatus()).extracting(TrichologyExamsDataset.StatusCount::count)
                .containsExactly(1L, 2L);
    }

    @Test
    void detailHasPtBrLabelsClassificationAndPlanTotal() {
        ReportDocument doc = document();

        assertThat(doc.title()).isEqualTo(ReportExportType.TRICHOLOGY_EXAMS.label());
        ReportTable detail = doc.sections().get(1);
        assertThat(detail.columns()).extracting(ReportDocument.Column::header).containsExactly("Data",
                "Exame de sangue", "Intervalo", "Paciente", "Tipo", "Profissional", "Situação", "Classificação",
                "RPS", "Plano", "Laudo");
        assertThat(detail.rows().get(0).cells()).containsExactly(FROM, FROM.minusDays(12), "12 dias antes",
                "Ana Souza", "Primeira avaliação", "Paulo", "Laudo publicado", "Ludwig II", "62",
                new Money(150_000L), "T73YABCD");
        assertThat(detail.rows().get(1).cells().get(4)).isEqualTo("Retorno");
        assertThat(detail.rows().get(1).cells().get(10)).isEqualTo("K2PQWXYZ (v2)");
        assertThat(detail.rows().get(2).cells()).containsExactly(FROM.plusDays(5), null, "", "—", "Primeira avaliação",
                "—", "Rascunho", "—", "—", null, "—");
        Row total = detail.rows().get(detail.rows().size() - 1);
        assertThat(total.cells().get(9)).isEqualTo(new Money(150_000L));
    }

    @Test
    void clinicalColumnsAreMaskedWithoutSensitivePermission() {
        ReportDocument masked = ReportFieldMasker.forExport(false).apply(document());
        List<Object> first = masked.sections().get(1).rows().get(0).cells();

        assertThat(first.get(3)).isEqualTo("Ana Souza");
        assertThat(first.get(7)).isEqualTo("—");
        assertThat(first.get(8)).isEqualTo("—");

        ReportDocument open = ReportFieldMasker.forExport(true).apply(document());
        assertThat(open.sections().get(1).rows().get(0).cells().get(7)).isEqualTo("Ludwig II");
    }
}
