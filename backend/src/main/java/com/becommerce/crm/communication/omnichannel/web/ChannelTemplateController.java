package com.becommerce.crm.communication.omnichannel.web;

import com.becommerce.crm.communication.omnichannel.application.dto.ApprovedTemplate;
import com.becommerce.crm.communication.omnichannel.application.dto.TemplateSyncStatus;
import com.becommerce.crm.communication.omnichannel.application.service.ChannelTemplateService;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Modelos aprovados pela Meta, por canal. */
@RestController
@RequestMapping("/api/v1/companies/{companyId}/templates")
public class ChannelTemplateController {

    private final ChannelTemplateService service;

    public ChannelTemplateController(ChannelTemplateService service) {
        this.service = service;
    }

    @GetMapping("/approved")
    @PreAuthorize("hasAnyAuthority('omnichannel:send', 'omnichannel:update')")
    public List<ApprovedTemplate> approved(
            @CurrentCompanyId("Você só pode acessar modelos da sua própria empresa.") UUID companyId,
            @RequestParam UUID channelId) {
        return service.approved(companyId, channelId);
    }

    @GetMapping("/sync")
    @PreAuthorize("hasAnyAuthority('omnichannel:send', 'omnichannel:update')")
    public TemplateSyncStatus status(
            @CurrentCompanyId("Você só pode acessar modelos da sua própria empresa.") UUID companyId,
            @RequestParam UUID channelId) {
        return service.syncStatus(companyId, channelId);
    }

    /** Aceita o pedido; a lista é atualizada em segundo plano. */
    @PostMapping("/sync")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @PreAuthorize("hasAuthority('omnichannel:update')")
    public TemplateSyncStatus sync(
            @CurrentCompanyId("Você só pode acessar modelos da sua própria empresa.") UUID companyId,
            @RequestParam UUID channelId) {
        return service.requestSync(companyId, channelId);
    }
}
