package com.becommerce.crm.communication.teamchat.application.dto;

import com.becommerce.crm.communication.omnichannel.application.dto.PresenceState;

import java.util.UUID;

public record TeamPerson(UUID id, String name, PresenceState presence) {
}
