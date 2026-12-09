package com.becommerce.crm.clinical.trichology.application.service;

import com.becommerce.crm.clinical.trichology.application.service.LabDocumentService.ExtractedLab;
import com.becommerce.crm.clinical.trichology.application.service.LabDocumentService.LabExtraction;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LabDocumentServiceConfidenceTest {

    private static ExtractedLab lab(String code, String label, String value, double conf) {
        return new ExtractedLab(code, label, new BigDecimal(value), null, label, null, conf);
    }

    private static LabExtraction of(ExtractedLab... labs) {
        return new LabExtraction(UUID.randomUUID(), null, List.of(labs), List.of(), null);
    }

    @Test
    void imageReadingNeverShowsFullConfidence() {
        var out = LabDocumentService.verify(of(lab("TSH", "TSH", "2.1", 1.0)), null);
        assertEquals(0.9, out.results().get(0).confidence());
    }

    @Test
    void pdfTextConfirmsValueAfterTheName() {
        String text = "Vitamina D (25-OH) 19 ng/mL 30 a 100 ng/mL\nHemoglobina 12,1 g/dL 12,0 a 16,0 g/dL";
        assertTrue(LabDocumentService.foundInText(text, lab("VITAMIN_D", "Vitamina D (25-OH)", "19", 1)));
        assertFalse(LabDocumentService.foundInText(text, lab("VITAMIN_D", "Vitamina D (25-OH)", "12", 1)));
        assertTrue(LabDocumentService.foundInText(text, lab("HEMOGLOBIN", "Hemoglobina", "12.1", 1)));
        assertFalse(LabDocumentService.foundInText(text, lab("HEMOGLOBIN", "Hemoglobina", "12.8", 1)));
    }

    @Test
    void wrongValueAgainstPdfTextDropsConfidence() {
        var out = LabDocumentService.verify(of(lab("HEMOGLOBIN", "Hemoglobina", "12.8", 1.0)),
                "Hemoglobina 12,1 g/dL 12,0 a 16,0 g/dL");
        assertEquals(0.5, out.results().get(0).confidence());
    }

    @Test
    void crossCheckFlagsDisagreementAndKeepsMissingMarker() {
        var a = of(lab("VITAMIN_D", "Vitamina D", "12", 1.0), lab("FERRITIN", "Ferritina", "18", 1.0));
        var b = of(lab("VITAMIN_D", "Vitamina D", "19", 1.0), lab("FERRITIN", "Ferritina", "18", 1.0),
                lab("FREE_T4", "T4 livre", "1.1", 1.0));
        var out = LabDocumentService.crossCheck(a, b).results();
        assertEquals(3, out.size());
        assertEquals(0.4, out.get(0).confidence());
        assertEquals(1.0, out.get(1).confidence());
        assertEquals("FREE_T4", out.get(2).markerCode());
        assertEquals(0.6, out.get(2).confidence());
    }
}
