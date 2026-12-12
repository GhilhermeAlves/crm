package com.becommerce.crm.sales.pipeline.web;

import com.becommerce.crm.sales.pipeline.application.service.OpportunityImportService;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/** "Importar oportunidades": planilha CSV para dentro do pipeline. */
@RestController
@RequestMapping("/api/v1/companies/{companyId}/pipelines/{pipelineId}/opportunities/import")
public class OpportunityImportController {

    private static final String DENIED = "Você só pode acessar pipelines da sua própria empresa.";
    private static final long MAX_BYTES = 5L * 1024 * 1024;

    private final OpportunityImportService service;

    public OpportunityImportController(OpportunityImportService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('opportunity:create')")
    public OpportunityImportService.Result importCsv(@CurrentCompanyId(DENIED) UUID companyId,
                                                     @PathVariable UUID pipelineId,
                                                     @RequestParam("file") MultipartFile file,
                                                     @AuthenticationPrincipal CurrentUser principal)
            throws IOException {
        if (file.isEmpty() || file.getSize() > MAX_BYTES) {
            return new OpportunityImportService.Result(0, List.of("Envie um CSV de até 5 MB."));
        }
        return service.run(companyId, pipelineId, new String(file.getBytes(), StandardCharsets.UTF_8),
                principal.userId());
    }
}
