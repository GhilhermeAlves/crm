package com.becommerce.crm.sales.pipeline.web;

import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.sales.pipeline.application.dto.BoardFilter;
import com.becommerce.crm.sales.pipeline.application.dto.BoardResponse;
import com.becommerce.crm.sales.pipeline.application.dto.BoardSort;
import com.becommerce.crm.sales.pipeline.application.dto.PipelineSettings;
import com.becommerce.crm.sales.pipeline.application.service.PipelineBoardService;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Quadro do funil e configuração das etapas. */
@RestController
@RequestMapping("/api/v1/companies/{companyId}")
public class PipelineBoardController {

    private static final String DENIED = "Você só pode acessar pipelines da sua própria empresa.";
    private static final int MAX_CARDS = 500;

    private final PipelineBoardService service;

    public PipelineBoardController(PipelineBoardService service) {
        this.service = service;
    }

    @GetMapping("/pipelines/{pipelineId}/board")
    @PreAuthorize("hasAuthority('opportunity:read')")
    public BoardResponse board(
            @CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID pipelineId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID assignedTo,
            @RequestParam(defaultValue = "false") boolean unassigned,
            @RequestParam(defaultValue = "false") boolean stale,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "POSITION") BoardSort sort,
            @RequestParam(defaultValue = "50") int limit) {
        return service.board(companyId, pipelineId,
                new BoardFilter(q, assignedTo, unassigned, stale, from, to, sort),
                Math.clamp(limit, 1, MAX_CARDS));
    }

    @GetMapping("/pipelines/{pipelineId}/settings")
    @PreAuthorize("hasAuthority('pipeline:view')")
    public PipelineSettings settings(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID pipelineId) {
        return service.settings(companyId, pipelineId);
    }

    @PutMapping("/pipelines/{pipelineId}/settings")
    @PreAuthorize("hasAuthority('pipeline:update')")
    public PipelineSettings saveSettings(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID pipelineId,
                                         @Valid @RequestBody PipelineSettings settings,
                                         @AuthenticationPrincipal CurrentUser principal) {
        return service.saveSettings(companyId, pipelineId, settings, principal.userId());
    }

    @GetMapping("/opportunities/assignees")
    @PreAuthorize("hasAuthority('opportunity:read')")
    public List<AgentOption> assignees(@CurrentCompanyId(DENIED) UUID companyId) {
        return service.assignees(companyId);
    }
}
