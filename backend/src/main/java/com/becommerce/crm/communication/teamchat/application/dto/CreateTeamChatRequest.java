package com.becommerce.crm.communication.teamchat.application.dto;

import com.becommerce.crm.communication.teamchat.domain.TeamChatKind;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/** {@code userIds} sem quem está criando. {@code name} só vale para grupo. */
public record CreateTeamChatRequest(@NotNull TeamChatKind kind, @Size(max = 80) String name,
                                    @NotEmpty @Size(max = 100) List<@NotNull UUID> userIds) {
}
