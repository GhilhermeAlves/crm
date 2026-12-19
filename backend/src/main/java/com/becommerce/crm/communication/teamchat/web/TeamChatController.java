package com.becommerce.crm.communication.teamchat.web;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.teamchat.application.dto.CreateTeamChatRequest;
import com.becommerce.crm.communication.teamchat.application.dto.TeamChatResponse;
import com.becommerce.crm.communication.teamchat.application.dto.TeamMessageResponse;
import com.becommerce.crm.communication.teamchat.application.dto.TeamPerson;
import com.becommerce.crm.communication.teamchat.application.service.TeamChatService;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Chat interno. O serviço confere, em cada operação, se a pessoa participa da conversa. */
@RestController
@RequestMapping("/api/v1/team-chats")
@PreAuthorize("hasAuthority('team-chat:use')")
public class TeamChatController {

    private final TeamChatService service;

    public TeamChatController(TeamChatService service) {
        this.service = service;
    }

    public record Created(UUID id) {
    }

    public record SendRequest(@NotBlank @Size(max = 4000) String body) {
    }

    public record ReadRequest(@NotNull Long upTo) {
    }

    public record RenameRequest(@NotBlank @Size(max = 80) String name) {
    }

    public record MembersRequest(@NotEmpty @Size(max = 100) List<@NotNull UUID> userIds) {
    }

    @GetMapping
    public List<TeamChatResponse> list(@AuthenticationPrincipal CurrentUser user) {
        return service.list(user.companyId(), user.userId());
    }

    @GetMapping("/people")
    public List<TeamPerson> people(@AuthenticationPrincipal CurrentUser user) {
        return service.people(user.companyId(), user.userId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Created create(@Valid @RequestBody CreateTeamChatRequest request,
                          @AuthenticationPrincipal CurrentUser user) {
        return new Created(service.create(user.companyId(), request, actor(user)));
    }

    @PutMapping("/{chatId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rename(@PathVariable UUID chatId, @Valid @RequestBody RenameRequest request,
                       @AuthenticationPrincipal CurrentUser user) {
        service.rename(user.companyId(), chatId, user.userId(), request.name());
    }

    /** Apaga a conversa para todos os participantes; exige permissão própria. */
    @DeleteMapping("/{chatId}")
    @PreAuthorize("hasAuthority('team-chat:delete')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID chatId, @AuthenticationPrincipal CurrentUser user) {
        service.delete(user.companyId(), chatId, user.userId());
    }

    @GetMapping("/{chatId}/messages")
    public List<TeamMessageResponse> messages(@PathVariable UUID chatId, @RequestParam(required = false) Long before,
                                              @AuthenticationPrincipal CurrentUser user) {
        return service.messages(user.companyId(), chatId, user.userId(), before);
    }

    @PostMapping("/{chatId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public TeamMessageResponse send(@PathVariable UUID chatId, @Valid @RequestBody SendRequest request,
                                    @AuthenticationPrincipal CurrentUser user) {
        return service.send(user.companyId(), chatId, request.body(), actor(user));
    }

    @PostMapping("/{chatId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@PathVariable UUID chatId, @Valid @RequestBody ReadRequest request,
                     @AuthenticationPrincipal CurrentUser user) {
        service.markRead(user.companyId(), chatId, user.userId(), request.upTo());
    }

    @PostMapping("/{chatId}/members")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addMembers(@PathVariable UUID chatId, @Valid @RequestBody MembersRequest request,
                           @AuthenticationPrincipal CurrentUser user) {
        service.addMembers(user.companyId(), chatId, user.userId(), request.userIds());
    }

    @DeleteMapping("/{chatId}/members/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable UUID chatId, @PathVariable UUID memberId,
                             @AuthenticationPrincipal CurrentUser user) {
        service.removeMember(user.companyId(), chatId, user.userId(), memberId);
    }

    private static Actor actor(CurrentUser user) {
        return new Actor(user.userId(), user.displayName());
    }
}
