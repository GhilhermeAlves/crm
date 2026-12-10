package com.becommerce.crm.communication.omnichannel.application.dto;

import java.util.List;
import java.util.UUID;

public record BulkResult(List<UUID> succeeded, List<Failure> failed) {

    public record Failure(UUID conversationId, String message) {
    }
}
