package com.becommerce.crm.clinical.trichology.application.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Leitura do exame enviado em segundo plano (a IA pode passar do tempo do gateway). */
@Component
public class LabExtractionWorker {

    private static final Logger log = LoggerFactory.getLogger(LabExtractionWorker.class);

    private final LabDocumentService service;

    public LabExtractionWorker(LabDocumentService service) {
        this.service = service;
    }

    @Async
    public void run(UUID companyId, UUID assessmentId, UUID documentId, String type, byte[] data, String sex) {
        try {
            service.readAndStore(companyId, assessmentId, documentId, type, data, sex);
        } catch (RuntimeException e) {
            log.warn("Leitura do exame {} falhou: {}", assessmentId, e.getClass().getSimpleName());
        }
    }
}
