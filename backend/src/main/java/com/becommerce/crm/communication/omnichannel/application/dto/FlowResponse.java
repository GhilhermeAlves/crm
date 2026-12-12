package com.becommerce.crm.communication.omnichannel.application.dto;

import java.util.List;
import java.util.UUID;

public record FlowResponse(UUID id, String name, boolean stopOnReply, List<FlowStep> steps) {
}
