package com.becommerce.crm.communication.omnichannel.web;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.SendTemplateRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.StartConversationRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.StartedConversation;
import com.becommerce.crm.communication.omnichannel.application.service.ChannelTemplateService;
import com.becommerce.crm.communication.omnichannel.application.service.ConversationStartService;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Iniciar conversa e enviar modelo aprovado. */
@RestController
@RequestMapping("/api/v1/omnichannel/inbox")
public class ConversationStartController {

    private final ConversationStartService startService;
    private final ChannelTemplateService templates;

    public ConversationStartController(ConversationStartService startService, ChannelTemplateService templates) {
        this.startService = startService;
        this.templates = templates;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('omnichannel:send')")
    public StartedConversation start(@Valid @RequestBody StartConversationRequest request,
                                     @AuthenticationPrincipal CurrentUser principal) {
        return new StartedConversation(startService.start(principal.companyId(), request, actor(principal)));
    }

    @PostMapping("/{conversationId}/messages/template")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('omnichannel:send')")
    public StartedConversation sendTemplate(@PathVariable UUID conversationId,
                                            @Valid @RequestBody SendTemplateRequest request,
                                            @AuthenticationPrincipal CurrentUser principal) {
        templates.send(principal.companyId(), conversationId, request.templateId(), request.values(),
                actor(principal));
        return new StartedConversation(conversationId);
    }

    private static Actor actor(CurrentUser principal) {
        return new Actor(principal.userId(), principal.displayName());
    }
}
