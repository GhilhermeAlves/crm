package com.becommerce.crm.reports.export.application.dto;

import com.becommerce.crm.reports.export.application.port.out.ReportDataGateway.TrichologyExamRow;

import java.util.List;

/** Exames tricológicos abertos no período: contagem por situação e lista detalhada. */
public record TrichologyExamsDataset(List<StatusCount> byStatus, List<TrichologyExamRow> rows) {

    /** Situação do exame (status de trichology_assessments) com a quantidade no período. */
    public record StatusCount(String status, long count) {}

    public long count() {
        return rows.size();
    }
}
